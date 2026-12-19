package by.kufar.monitor.filter;

import by.kufar.monitor.config.WatchConfig;
import by.kufar.monitor.kufar.AdParser;
import by.kufar.monitor.model.AdListing;
import by.kufar.monitor.model.MatchResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

public final class ListingFilter {
    private ListingFilter() {
    }

    public static Optional<MatchResult> match(WatchConfig watch, AdListing ad, BigDecimal bynPerUsd) {
        if (watch.isApartment()) {
            return matchApartment(watch, ad, bynPerUsd);
        }
        return matchGoods(watch, ad);
    }

    public static boolean apartmentNeedsDetails(WatchConfig watch, AdListing ad, BigDecimal bynPerUsd) {
        if (!watch.isApartment()) {
            return false;
        }
        return preliminaryApartment(watch, ad, bynPerUsd);
    }

    private static Optional<MatchResult> matchGoods(WatchConfig watch, AdListing ad) {
        if (watch.freeOnly) {
            boolean free = ad.free || (ad.priceByn != null && ad.priceByn.compareTo(BigDecimal.ZERO) == 0);
            if (!free) {
                return Optional.empty();
            }
            MatchResult result = new MatchResult(ad, watch.name, false);
            result.priceUsd = ad.priceUsd;
            return Optional.of(result);
        }
        if (ad.priceByn == null || watch.maxPriceByn == null) {
            return Optional.empty();
        }
        if (ad.priceByn.compareTo(BigDecimal.ZERO) <= 0
                || ad.priceByn.compareTo(BigDecimal.valueOf(watch.maxPriceByn)) > 0) {
            return Optional.empty();
        }
        if (watch.excludeKeywords != null && !watch.excludeKeywords.isEmpty()
                && TextMatch.containsAnyKeyword(ad.text(), watch.excludeKeywords)) {
            return Optional.empty();
        }
        if (!TextMatch.containsAnyKeyword(ad.text(), watch.keywords)) {
            return Optional.empty();
        }
        if (watch.qualityFilter && !ClothesFilter.accepts(watch, ad)) {
            return Optional.empty();
        }
        MatchResult result = new MatchResult(ad, watch.name, false);
        result.priceUsd = ad.priceUsd;
        return Optional.of(result);
    }

    private static Optional<MatchResult> matchApartment(WatchConfig watch, AdListing ad, BigDecimal bynPerUsd) {
        if (!preliminaryApartment(watch, ad, bynPerUsd)) {
            return Optional.empty();
        }
        if (TextMatch.isShareOrRoom(ad.category, ad.text())) {
            return Optional.empty();
        }

        BigDecimal priceUsd = AdParser.resolveUsd(ad, bynPerUsd);
        BigDecimal pricePerM2 = priceUsd.divide(ad.sizeM2, 2, RoundingMode.HALF_UP);
        int rooms = TextMatch.roomsFromTitle(ad.title, ad.rooms);

        boolean accepted;
        if (rooms <= 1) {
            accepted = pricePerM2.compareTo(BigDecimal.valueOf(watch.oneRoomMaxPricePerM2Usd)) <= 0
                    || priceUsd.compareTo(BigDecimal.valueOf(watch.oneRoomMaxPriceUsd)) <= 0;
        } else if (rooms == 2) {
            accepted = pricePerM2.compareTo(BigDecimal.valueOf(watch.twoRoomMaxPricePerM2Usd)) <= 0;
        } else {
            accepted = true;
        }
        if (!accepted) {
            return Optional.empty();
        }

        MatchResult result = new MatchResult(ad, watch.name, true);
        result.priceUsd = priceUsd;
        result.pricePerM2Usd = pricePerM2;
        result.rooms = rooms;
        String text = ad.text();
        if (TextMatch.urgent(text)) {
            result.flags.add("срочно");
        }
        if (TextMatch.bargain(text)) {
            result.flags.add("торг");
        }
        if (TextMatch.cleanSale(text)) {
            result.flags.add("чистая продажа");
        }
        return Optional.of(result);
    }

    private static boolean preliminaryApartment(WatchConfig watch, AdListing ad, BigDecimal bynPerUsd) {
        if (ad.photoCount() < watch.minPhotos) {
            return false;
        }
        Integer rooms = TextMatch.roomsFromTitle(ad.title, ad.rooms);
        if (rooms == null || ad.sizeM2 == null || ad.sizeM2.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        if ("1040".equals(ad.category)) {
            return false;
        }
        BigDecimal priceUsd = AdParser.resolveUsd(ad, bynPerUsd);
        if (priceUsd == null || priceUsd.compareTo(BigDecimal.valueOf(watch.maxPriceUsd)) > 0) {
            return false;
        }
        return !TextMatch.isShareOrRoom(ad.category, ad.title + "\n" + ad.bodyShort);
    }
}
