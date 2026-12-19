package by.kufar.monitor.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class AdListing {
    public long adId;
    public String title = "";
    public String body = "";
    public String bodyShort = "";
    public String link = "";
    public BigDecimal priceByn;
    public BigDecimal priceUsd;
    public String currency = "";
    public String category = "";
    public String region = "";
    public String area = "";
    public String address = "";
    public String metro = "";
    public String brand = "";
    public String condition = "";
    public String sellerName = "";
    public boolean companyAd;
    public boolean free;
    public boolean newBuilding;
    public Integer rooms;
    public BigDecimal sizeM2;
    public String floor = "";
    public String floorsTotal = "";
    public List<String> imagePaths = new ArrayList<>();

    public String text() {
        return String.join("\n",
                nullToEmpty(title),
                nullToEmpty(body),
                nullToEmpty(bodyShort),
                nullToEmpty(brand));
    }

    public String location() {
        List<String> parts = new ArrayList<>();
        if (!region.isBlank()) {
            parts.add(region);
        }
        if (!area.isBlank() && !area.equals(region)) {
            parts.add(area);
        }
        return String.join(", ", parts);
    }

    public int photoCount() {
        return imagePaths.size();
    }

    public String firstImageUrl() {
        if (imagePaths.isEmpty()) {
            return null;
        }
        return "https://rms.kufar.by/v1/gallery/" + imagePaths.get(0);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
