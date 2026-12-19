package by.kufar.monitor.kufar;

import by.kufar.monitor.model.AdListing;
import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public final class AdParser {
    private AdParser() {
    }

    public static AdListing parse(JsonNode node) {
        AdListing ad = new AdListing();
        ad.adId = node.path("ad_id").asLong();
        ad.title = text(node, "subject");
        ad.body = text(node, "body");
        ad.bodyShort = text(node, "body_short");
        ad.link = text(node, "ad_link");
        ad.currency = text(node, "currency");
        ad.category = text(node, "category");
        ad.priceByn = minorToMajor(node.path("price_byn"));
        ad.priceUsd = minorToMajor(node.path("price_usd"));
        ad.companyAd = node.path("company_ad").asBoolean(false);

        readParameters(ad, node.path("ad_parameters"));
        readParameters(ad, node.path("account_parameters"));
        readImages(ad, node.path("images"));
        if (ad.link.isBlank() && ad.adId > 0) {
            ad.link = "https://www.kufar.by/item/" + ad.adId;
        }
        if (ad.priceByn != null && ad.priceByn.compareTo(java.math.BigDecimal.ZERO) == 0) {
            ad.free = true;
        }
        return ad;
    }

    public static void mergeDetails(AdListing ad, JsonNode details) {
        if (details == null || details.isMissingNode() || details.isNull()) {
            return;
        }
        JsonNode source = details.has("result") ? details.get("result") : details;
        String body = text(source, "body");
        if (!body.isBlank()) {
            ad.body = body;
        }
        String bodyShort = text(source, "body_short");
        if (!bodyShort.isBlank()) {
            ad.bodyShort = bodyShort;
        }
        if (ad.priceUsd == null) {
            ad.priceUsd = minorToMajor(source.path("price_usd"));
        }
        if (ad.priceByn == null) {
            ad.priceByn = minorToMajor(source.path("price_byn"));
        }
        if (source.has("company_ad")) {
            ad.companyAd = source.path("company_ad").asBoolean(ad.companyAd);
        }
        readParameters(ad, source.path("ad_parameters"));
        readParameters(ad, source.path("account_parameters"));
        if (ad.imagePaths.isEmpty()) {
            readImages(ad, source.path("images"));
        }
    }

    public static BigDecimal resolveUsd(AdListing ad, BigDecimal bynPerUsd) {
        if (ad.priceUsd != null) {
            return ad.priceUsd;
        }
        if (ad.priceByn != null && bynPerUsd != null && bynPerUsd.compareTo(BigDecimal.ZERO) > 0) {
            return ad.priceByn.divide(bynPerUsd, 2, RoundingMode.HALF_UP);
        }
        return null;
    }

    private static void readParameters(AdListing ad, JsonNode parameters) {
        if (parameters == null || !parameters.isArray()) {
            return;
        }
        for (JsonNode parameter : parameters) {
            String key = parameter.path("p").asText("");
            switch (key) {
                case "region" -> ad.region = display(parameter);
                case "area" -> ad.area = display(parameter);
                case "address" -> ad.address = firstNonBlank(raw(parameter), display(parameter));
                case "metro" -> ad.metro = display(parameter);
                case "rooms" -> ad.rooms = parseRooms(parameter);
                case "size" -> ad.sizeM2 = decimal(parameter.path("v"));
                case "floor" -> ad.floor = display(parameter);
                case "re_number_floors" -> ad.floorsTotal = display(parameter);
                case "flat_new_building" -> ad.newBuilding = parameter.path("v").asBoolean(false)
                        || "true".equalsIgnoreCase(parameter.path("v").asText())
                        || "Да".equalsIgnoreCase(display(parameter));
                case "name", "trademark" -> {
                    if (ad.sellerName.isBlank()) {
                        ad.sellerName = firstNonBlank(display(parameter), raw(parameter));
                    }
                }
                case "category" -> {
                    if (ad.category.isBlank()) {
                        ad.category = parameter.path("v").asText(ad.category);
                    }
                }
                case "condition" -> ad.condition = firstNonBlank(display(parameter), raw(parameter));
                case "remuneration_type" -> ad.free = "2".equals(raw(parameter))
                        || display(parameter).toLowerCase().contains("бесплат");
                default -> {
                    if (key.endsWith("_brand") || "brand".equals(key)) {
                        ad.brand = display(parameter);
                    }
                }
            }
        }
    }

    private static void readImages(AdListing ad, JsonNode images) {
        if (images == null || !images.isArray()) {
            return;
        }
        List<String> paths = new ArrayList<>();
        for (JsonNode image : images) {
            String path = image.path("path").asText("");
            if (!path.isBlank()) {
                paths.add(path);
            }
        }
        if (!paths.isEmpty()) {
            ad.imagePaths = paths;
        }
    }

    private static Integer parseRooms(JsonNode parameter) {
        String raw = parameter.path("v").asText("");
        if (raw.isBlank()) {
            raw = display(parameter);
        }
        if (raw.contains("5")) {
            return 5;
        }
        if ("6".equals(raw) || raw.toLowerCase().contains("студ")) {
            return 1;
        }
        try {
            return Integer.parseInt(raw.replaceAll("[^0-9]", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal minorToMajor(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String raw = node.asText("");
        if (raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw).movePointLeft(2);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal decimal(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        try {
            return new BigDecimal(node.asText());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String display(JsonNode parameter) {
        JsonNode value = parameter.get("vl");
        if (value == null || value.isNull()) {
            return raw(parameter);
        }
        if (value.isArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonNode item : value) {
                String text = item.asText("");
                if (!text.isBlank()) {
                    parts.add(text);
                }
            }
            return String.join(", ", parts);
        }
        String text = value.asText("");
        return text.isBlank() ? raw(parameter) : text;
    }

    private static String raw(JsonNode parameter) {
        JsonNode value = parameter.get("v");
        if (value == null || value.isNull()) {
            return "";
        }
        if (value.isArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonNode item : value) {
                parts.add(item.asText(""));
            }
            return String.join(", ", parts);
        }
        return value.asText("");
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        return value.asText("");
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }
}
