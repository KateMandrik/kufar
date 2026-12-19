package by.kufar.monitor.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class WatchConfig {
    public String id;
    public String name;
    public String type;
    public boolean enabled = true;
    public List<Integer> categories = new ArrayList<>();
    public List<String> keywords = new ArrayList<>();
    public List<String> excludeKeywords = new ArrayList<>();
    public List<String> priorityKeywords = new ArrayList<>();
    public List<String> brandQueries = new ArrayList<>();
    public boolean qualityFilter;
    public boolean freeOnly;
    public Double minPriceByn;
    public Double maxPriceByn;
    public Double brandedMaxPriceByn;
    public Double premiumMaxPriceByn;
    public String dealType;
    public Integer region;
    public Double maxPriceUsd;
    public Integer minPhotos;
    public Double oneRoomMaxPricePerM2Usd;
    public Double oneRoomMaxPriceUsd;
    public Double twoRoomMaxPricePerM2Usd;
    public int pages = 1;
    public Integer maxAdsPerPost;

    public int postLimit() {
        if (maxAdsPerPost != null && maxAdsPerPost > 0) {
            return maxAdsPerPost;
        }
        if (isApartment()) {
            return 3;
        }
        if ("books".equalsIgnoreCase(id)) {
            return 4;
        }
        return 7;
    }

    public boolean isApartment() {
        return "apartment".equalsIgnoreCase(type);
    }

    public boolean isGoods() {
        return "goods".equalsIgnoreCase(type);
    }

    public void validate() {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("У watch должен быть id");
        }
        if (!isApartment() && !isGoods()) {
            throw new IllegalArgumentException("watch " + id + ": type должен быть goods или apartment");
        }
        if (!freeOnly && (categories == null || categories.isEmpty())) {
            throw new IllegalArgumentException("watch " + id + ": не заданы categories");
        }
        if (pages < 1) {
            throw new IllegalArgumentException("watch " + id + ": pages должен быть >= 1");
        }
        if (isGoods() && maxPriceByn == null) {
            throw new IllegalArgumentException("watch " + id + ": для goods нужен maxPriceByn");
        }
        if (isApartment()) {
            if (maxPriceUsd == null || minPhotos == null
                    || oneRoomMaxPricePerM2Usd == null || oneRoomMaxPriceUsd == null
                    || twoRoomMaxPricePerM2Usd == null) {
                throw new IllegalArgumentException("watch " + id + ": не хватает порогов для квартир");
            }
        }
    }
}
