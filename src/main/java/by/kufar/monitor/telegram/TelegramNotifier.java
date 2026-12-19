package by.kufar.monitor.telegram;

import by.kufar.monitor.filter.TextMatch;
import by.kufar.monitor.filter.VintageRanker;
import by.kufar.monitor.kufar.KufarClient;
import by.kufar.monitor.model.AdListing;
import by.kufar.monitor.model.MatchResult;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

public class TelegramNotifier {
    private static final Logger LOG = Logger.getLogger(TelegramNotifier.class.getName());

    private final String token;
    private final String chatId;
    private final boolean dryRun;
    private final KufarClient kufarClient;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    public TelegramNotifier(String token, String chatId, boolean dryRun, KufarClient kufarClient) {
        this.token = token;
        this.chatId = chatId;
        this.dryRun = dryRun;
        this.kufarClient = kufarClient;
    }

    public void sendDigest(String watchName, List<MatchResult> matches) throws IOException, InterruptedException {
        if (matches == null || matches.isEmpty()) {
            return;
        }
        List<MatchResult> withPhotos = new ArrayList<>();
        List<byte[]> photos = new ArrayList<>();
        for (MatchResult match : matches) {
            String photoUrl = match.ad.firstImageUrl();
            if (photoUrl == null) {
                LOG.warning("Пропуск объявления без фото: " + match.ad.adId);
                continue;
            }
            try {
                photos.add(kufarClient.download(photoUrl));
                withPhotos.add(match);
            } catch (IOException ex) {
                LOG.warning("Не скачалось фото объявления " + match.ad.adId + ": " + ex.getMessage());
            }
        }
        if (withPhotos.isEmpty()) {
            throw new IOException("Для поста «" + watchName + "» не удалось получить ни одного фото");
        }
        if (dryRun) {
            System.out.println("-----");
            for (int i = 0; i < withPhotos.size(); i++) {
                System.out.println(albumCaption(watchName, withPhotos.get(i), i + 1, withPhotos.size())
                        .replaceAll("<[^>]+>", ""));
                System.out.println();
            }
            System.out.println("-----");
            return;
        }
        if (withPhotos.size() == 1) {
            sendPhoto(photos.get(0), albumCaption(watchName, withPhotos.get(0), 1, 1));
            return;
        }
        sendAlbum(watchName, withPhotos, photos);
    }

    public void send(MatchResult match) throws IOException, InterruptedException {
        String caption = caption(match);
        if (dryRun) {
            System.out.println("-----");
            System.out.println(caption.replaceAll("<[^>]+>", ""));
            System.out.println("-----");
            return;
        }

        String photoUrl = match.ad.firstImageUrl();
        if (photoUrl != null) {
            try {
                byte[] photo = kufarClient.download(photoUrl);
                sendPhoto(photo, caption);
                return;
            } catch (IOException ex) {
                LOG.warning("Фото не отправилось, уходит текст: " + ex.getMessage());
            }
        }
        sendMessage(caption, false);
    }

    String albumCaption(String watchName, MatchResult match, int index, int total) {
        StringBuilder text = new StringBuilder();
        text.append("<b>Раздел: ").append(escape(watchName)).append("</b>\n");
        if (index == 1) {
            text.append("Подборка из ").append(total).append(" объявлений\n");
        }
        text.append("<b>").append(index).append('/').append(total).append("</b>\n");
        text.append(itemBlock(match));
        String tags = searchTags(watchName, match);
        String caption = text.toString().trim();
        int limit = 1024 - tags.length() - 1;
        if (caption.length() > limit) {
            caption = caption.substring(0, Math.max(0, limit - 3)) + "...";
        }
        return caption + "\n" + tags;
    }

    String digest(String watchName, List<MatchResult> matches) {
        StringBuilder text = new StringBuilder();
        text.append("<b>").append(escape(watchName)).append("</b>\n");
        text.append("Подборка из ").append(matches.size()).append(" объявлений\n");
        int index = 1;
        for (MatchResult match : matches) {
            text.append('\n').append(index++).append(". ").append(itemBlock(match));
        }
        String result = text.toString().trim();
        return result.length() <= 4096 ? result : result.substring(0, 4093) + "...";
    }

    private String itemBlock(MatchResult match) {
        AdListing ad = match.ad;
        StringBuilder text = new StringBuilder();
        text.append("<b>").append(escape(ad.title)).append("</b>\n");
        if (match.apartment) {
            text.append("Цена: ").append(money(match.priceUsd)).append(" $");
            text.append(" · ").append(money(match.pricePerM2Usd)).append(" $/м²\n");
            text.append("Комнат: ").append(match.rooms);
            text.append(" · ").append(ad.sizeM2.stripTrailingZeros().toPlainString()).append(" м²");
            text.append(" · этаж ").append(floor(ad)).append('\n');
            text.append("Адрес: ").append(escape(address(ad))).append('\n');
            text.append("Продавец: ").append(sellerLabel(ad)).append('\n');
            if (!match.flags.isEmpty()) {
                text.append("Пометки: ").append(escape(String.join(", ", match.flags))).append('\n');
            }
        } else {
            if (ad.free || (ad.priceByn != null && ad.priceByn.compareTo(java.math.BigDecimal.ZERO) == 0)) {
                text.append("Цена: бесплатно\n");
            } else {
                text.append("Цена: ").append(plain(ad.priceByn)).append(" BYN");
                if (ad.priceUsd != null) {
                    text.append(" / ").append(plain(ad.priceUsd)).append(" $");
                }
                text.append('\n');
            }
            if (!ad.brand.isBlank() && !"Другой".equalsIgnoreCase(ad.brand)) {
                text.append("Бренд: ").append(escape(ad.brand)).append('\n');
            }
            if (!ad.condition.isBlank()) {
                text.append("Состояние: ").append(escape(ad.condition)).append('\n');
            }
            if (!ad.location().isBlank()) {
                text.append("Город/район: ").append(escape(ad.location())).append('\n');
            }
        }
        text.append("<a href=\"").append(escape(ad.link)).append("\">Открыть объявление</a>\n");
        return text.toString();
    }

    static String searchTags(String watchName, MatchResult match) {
        StringBuilder tags = new StringBuilder("#куфар");
        String section = TextMatch.normalize(watchName);
        if (section.contains("винтаж")) {
            tags.append(" #винтаж");
            switch (VintageRanker.group(match)) {
                case "figurine" -> tags.append(" #статуэтки");
                case "jewelry" -> tags.append(" #украшения");
                case "bag" -> tags.append(" #сумки");
                case "dish" -> tags.append(" #посуда #кухня");
                case "interior" -> tags.append(" #интерьер");
                default -> tags.append(" #аксессуары");
            }
        } else if (section.contains("одежда")) {
            tags.append(" #одежда #аксессуары");
        } else if (section.contains("книг")) {
            tags.append(" #книги");
        } else if (section.contains("квартир")) {
            tags.append(" #квартиры #минск #продажа");
        } else if (section.contains("бесплат")) {
            tags.append(" #бесплатно #даром");
        }
        return tags.toString();
    }

    private static String sellerLabel(AdListing ad) {
        if (!ad.companyAd) {
            return "прямой владелец";
        }
        return "застройщик";
    }

    String caption(MatchResult match) {
        AdListing ad = match.ad;
        StringBuilder text = new StringBuilder();
        text.append("<b>").append(escape(match.watchName)).append("</b>\n");
        text.append("<b>").append(escape(ad.title)).append("</b>\n");
        if (match.apartment) {
            text.append("Цена: ").append(money(match.priceUsd)).append(" $\n");
            text.append("Цена за м²: ").append(money(match.pricePerM2Usd)).append(" $\n");
            text.append("Комнат: ").append(match.rooms).append('\n');
            text.append("Площадь: ").append(ad.sizeM2.stripTrailingZeros().toPlainString()).append(" м²\n");
            text.append("Этаж: ").append(floor(ad)).append('\n');
            text.append("Адрес: ").append(escape(address(ad))).append('\n');
            if (!match.flags.isEmpty()) {
                text.append("Пометки: ").append(escape(String.join(", ", match.flags))).append('\n');
            }
        } else if (ad.free || (ad.priceByn != null && ad.priceByn.compareTo(java.math.BigDecimal.ZERO) == 0)) {
            text.append("Цена: бесплатно\n");
            if (!ad.location().isBlank()) {
                text.append("Город/район: ").append(escape(ad.location())).append('\n');
            }
        } else {
            text.append("Цена: ").append(plain(ad.priceByn)).append(" BYN");
            if (ad.priceUsd != null) {
                text.append(" / ").append(plain(ad.priceUsd)).append(" $");
            }
            text.append('\n');
            if (!ad.location().isBlank()) {
                text.append("Город/район: ").append(escape(ad.location())).append('\n');
            }
        }
        text.append("<a href=\"").append(escape(ad.link)).append("\">Открыть объявление</a>");
        String tags = searchTags(match.watchName, match);
        String caption = text.toString();
        int limit = 1024 - tags.length() - 1;
        if (caption.length() > limit) {
            caption = caption.substring(0, Math.max(0, limit - 3)) + "...";
        }
        return caption + "\n" + tags;
    }

    private void sendAlbum(String watchName, List<MatchResult> matches, List<byte[]> photos)
            throws IOException, InterruptedException {
        String boundary = "----KufarMonitor" + UUID.randomUUID();
        ObjectMapper mapper = new ObjectMapper();
        ArrayNode media = mapper.createArrayNode();
        for (int i = 0; i < matches.size(); i++) {
            ObjectNode item = mapper.createObjectNode();
            item.put("type", "photo");
            item.put("media", "attach://photo" + i);
            item.put("caption", albumCaption(watchName, matches.get(i), i + 1, matches.size()));
            item.put("parse_mode", "HTML");
            media.add(item);
        }

        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeField(body, boundary, "chat_id", chatId);
        writeField(body, boundary, "media", mapper.writeValueAsString(media));
        for (int i = 0; i < photos.size(); i++) {
            body.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            body.write(("Content-Disposition: form-data; name=\"photo" + i + "\"; filename=\"ad" + i + ".jpg\"\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            body.write("Content-Type: image/jpeg\r\n\r\n".getBytes(StandardCharsets.UTF_8));
            body.write(photos.get(i));
            body.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder(URI.create(api("sendMediaGroup")))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        expectOk(http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)));
    }

    private void sendPhoto(byte[] photo, String caption) throws IOException, InterruptedException {
        String boundary = "----KufarMonitor" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeField(body, boundary, "chat_id", chatId);
        writeField(body, boundary, "caption", caption);
        writeField(body, boundary, "parse_mode", "HTML");
        body.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        body.write("Content-Disposition: form-data; name=\"photo\"; filename=\"ad.jpg\"\r\n".getBytes(StandardCharsets.UTF_8));
        body.write("Content-Type: image/jpeg\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        body.write(photo);
        body.write("\r\n".getBytes(StandardCharsets.UTF_8));
        body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder(URI.create(api("sendPhoto")))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        expectOk(http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)));
    }

    private void sendMessage(String text, boolean disablePreview) throws IOException, InterruptedException {
        String payload = "chat_id=" + encode(chatId)
                + "&parse_mode=HTML"
                + "&disable_web_page_preview=" + disablePreview
                + "&text=" + encode(text);
        HttpRequest request = HttpRequest.newBuilder(URI.create(api("sendMessage")))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();
        expectOk(http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)));
    }

    private void expectOk(HttpResponse<String> response) throws IOException {
        if (response.statusCode() >= 400 || !response.body().contains("\"ok\":true")) {
            throw new IOException("Telegram ошибка HTTP " + response.statusCode() + ": " + response.body());
        }
    }

    private String api(String method) {
        return "https://api.telegram.org/bot" + token + "/" + method;
    }

    private static void writeField(ByteArrayOutputStream body, String boundary, String name, String value)
            throws IOException {
        body.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(value.getBytes(StandardCharsets.UTF_8));
        body.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private static String floor(AdListing ad) {
        if (ad.floor.isBlank() && ad.floorsTotal.isBlank()) {
            return "не указан";
        }
        if (ad.floorsTotal.isBlank()) {
            return ad.floor;
        }
        if (ad.floor.isBlank()) {
            return "?/" + ad.floorsTotal;
        }
        return ad.floor + "/" + ad.floorsTotal;
    }

    private static String address(AdListing ad) {
        StringBuilder text = new StringBuilder();
        if (!ad.address.isBlank()) {
            text.append(ad.address);
        } else if (!ad.location().isBlank()) {
            text.append(ad.location());
        } else {
            text.append("не указан");
        }
        if (!ad.metro.isBlank()) {
            text.append(", метро ").append(ad.metro);
        }
        return text.toString();
    }

    private static String money(BigDecimal value) {
        if (value == null) {
            return "н/д";
        }
        return value.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private static String plain(BigDecimal value) {
        if (value == null) {
            return "н/д";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String encode(String value) {
        return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
