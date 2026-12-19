package by.kufar.monitor.kufar;

import by.kufar.monitor.config.AppConfig;
import by.kufar.monitor.model.AdListing;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;

public class KufarClient {
    private static final Logger LOG = Logger.getLogger(KufarClient.class.getName());
    private static final String SEARCH_URL = "https://api.kufar.by/search-api/v2/search/rendered-paginated";
    private static final String ITEM_URL = "https://api.kufar.by/search-api/v2/item/%d/rendered";
    private static final String RATE_URL = "https://api.nbrb.by/exrates/rates/USD?parammode=2";

    private final AppConfig config;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final ObjectMapper mapper = new ObjectMapper();
    private boolean firstRequest = true;

    public KufarClient(AppConfig config) {
        this.config = config;
    }

    public SearchPage searchPage(Map<String, String> params) throws IOException, InterruptedException {
        pause();
        JsonNode root = getJson(SEARCH_URL + "?" + query(params));
        List<AdListing> ads = new ArrayList<>();
        for (JsonNode node : root.path("ads")) {
            ads.add(AdParser.parse(node));
        }
        String next = null;
        for (JsonNode page : root.path("pagination").path("pages")) {
            if ("next".equals(page.path("label").asText())) {
                String token = page.path("token").asText("");
                if (!token.isBlank()) {
                    next = token;
                }
            }
        }
        return new SearchPage(ads, next);
    }

    public void enrich(AdListing ad) throws IOException, InterruptedException {
        pause();
        JsonNode details = getJson(ITEM_URL.formatted(ad.adId));
        AdParser.mergeDetails(ad, details);
    }

    public BigDecimal usdRate() throws IOException, InterruptedException {
        pause();
        JsonNode root = getJson(RATE_URL);
        BigDecimal rate = root.path("Cur_OfficialRate").decimalValue();
        int scale = root.path("Cur_Scale").asInt(1);
        if (scale > 1) {
            rate = rate.divide(BigDecimal.valueOf(scale));
        }
        return rate;
    }

    public byte[] download(String url) throws IOException, InterruptedException {
        pause();
        HttpRequest request = baseRequest(url).GET().build();
        HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() >= 400) {
            throw new IOException("Не удалось скачать " + url + ": HTTP " + response.statusCode());
        }
        return response.body();
    }

    private JsonNode getJson(String url) throws IOException, InterruptedException {
        HttpRequest request = baseRequest(url)
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() >= 400) {
            throw new IOException("Kufar ответил HTTP " + response.statusCode() + " на " + url);
        }
        return mapper.readTree(response.body());
    }

    private HttpRequest.Builder baseRequest(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(25))
                .header("User-Agent", config.userAgent)
                .header("Accept-Language", "ru-RU,ru;q=0.9");
    }

    private void pause() throws InterruptedException {
        if (firstRequest) {
            firstRequest = false;
            return;
        }
        int min = config.requestDelaySecondsMin;
        int max = config.requestDelaySecondsMax;
        int delay = min == max ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
        LOG.info("Пауза " + delay + " с перед следующим запросом");
        Thread.sleep(delay * 1000L);
    }

    private static String query(Map<String, String> params) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (entry.getValue() == null || entry.getValue().isBlank()) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append('&');
            }
            builder.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        return builder.toString();
    }

    public static Map<String, String> params() {
        return new LinkedHashMap<>();
    }

    public record SearchPage(List<AdListing> ads, String nextCursor) {
    }
}
