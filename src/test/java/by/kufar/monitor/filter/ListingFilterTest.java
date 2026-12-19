package by.kufar.monitor.filter;

import by.kufar.monitor.config.WatchConfig;
import by.kufar.monitor.model.AdListing;
import by.kufar.monitor.model.MatchResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListingFilterTest {

    @Test
    void rejectsShareRoomAndFewPhotos() {
        WatchConfig watch = apartmentWatch();

        AdListing share = apartment("Продается 1/2 доли в квартире", 2, "50", "90000", 8);
        AdListing room = apartment("Продам комнату в центре", 2, "50", "40000", 8);
        AdListing fewPhotos = apartment("Светлая квартира", 2, "50", "80000", 4);

        assertTrue(ListingFilter.match(watch, share, rate()).isEmpty());
        assertTrue(ListingFilter.match(watch, room, rate()).isEmpty());
        assertTrue(ListingFilter.match(watch, fewPhotos, rate()).isEmpty());
    }

    @Test
    void keepsTwoRoomApartmentTitle() {
        WatchConfig watch = apartmentWatch();
        AdListing ad = apartment("Продается 2-комнатная квартира", 2, "50", "90000", 6);

        Optional<MatchResult> match = ListingFilter.match(watch, ad, rate());

        assertTrue(match.isPresent());
        assertEquals(0, new BigDecimal("1800.00").compareTo(match.get().pricePerM2Usd));
    }

    @Test
    void appliesRoomSpecificThresholds() {
        WatchConfig watch = apartmentWatch();

        AdListing oneRoomCheapMeter = apartment("1-комнатная", 1, "40", "86000", 6);
        AdListing oneRoomCheapTotal = apartment("1-комнатная", 1, "35", "84000", 6);
        AdListing oneRoomExpensive = apartment("1-комнатная", 1, "35", "90000", 6);
        AdListing twoRoomOk = apartment("2-комнатная", 2, "50", "97500", 6);
        AdListing twoRoomExpensive = apartment("2-комнатная", 2, "50", "98000", 6);
        AdListing threeRoom = apartment("3-комнатная", 3, "70", "99000", 6);
        AdListing threeRoomAtCap = apartment("3-комнатная", 3, "70", "100000", 6);
        AdListing overCap = apartment("3-комнатная", 3, "70", "100000.01", 6);

        assertTrue(ListingFilter.match(watch, oneRoomCheapMeter, rate()).isPresent());
        assertTrue(ListingFilter.match(watch, oneRoomCheapTotal, rate()).isPresent());
        assertTrue(ListingFilter.match(watch, oneRoomExpensive, rate()).isEmpty());
        assertTrue(ListingFilter.match(watch, twoRoomOk, rate()).isPresent());
        assertTrue(ListingFilter.match(watch, twoRoomExpensive, rate()).isEmpty());
        assertTrue(ListingFilter.match(watch, threeRoom, rate()).isPresent());
        assertTrue(ListingFilter.match(watch, threeRoomAtCap, rate()).isPresent());
        assertTrue(ListingFilter.match(watch, overCap, rate()).isEmpty());
    }

    @Test
    void marksDealFlags() {
        WatchConfig watch = apartmentWatch();
        AdListing ad = apartment("Срочно продам, торг, чистая продажа", 3, "70", "90000", 6);

        MatchResult match = ListingFilter.match(watch, ad, rate()).orElseThrow();

        assertEquals(List.of("срочно", "торг", "чистая продажа"), match.flags);
    }

    @Test
    void filtersGoodsByKeywordAndPrice() {
        WatchConfig watch = new WatchConfig();
        watch.id = "clothes";
        watch.name = "Одежда";
        watch.type = "goods";
        watch.categories = List.of(8080);
        watch.keywords = List.of("Zara", "шерсть");
        watch.maxPriceByn = 50.0;

        AdListing ok = goods("Пальто Zara", "40");
        AdListing expensive = goods("Пальто Zara", "80");
        AdListing other = goods("Куртка без бренда", "20");

        assertTrue(ListingFilter.match(watch, ok, rate()).isPresent());
        assertTrue(ListingFilter.match(watch, expensive, rate()).isEmpty());
        assertTrue(ListingFilter.match(watch, other, rate()).isEmpty());
        assertFalse(TextMatch.isShareOrRoom("1010", "Продается 2-комнатная квартира"));
        assertFalse(TextMatch.bargain("Цена указана с учетом скидки при полной оплате"));
        assertTrue(TextMatch.bargain("Возможен торг"));
        assertEquals(2, TextMatch.roomsFromTitle("Евродвушка в доме Медитерранеан", 1));
    }

    private static WatchConfig apartmentWatch() {
        WatchConfig watch = new WatchConfig();
        watch.id = "flats";
        watch.name = "Квартиры";
        watch.type = "apartment";
        watch.categories = List.of(1010);
        watch.maxPriceUsd = 100000.0;
        watch.minPhotos = 5;
        watch.oneRoomMaxPricePerM2Usd = 2150.0;
        watch.oneRoomMaxPriceUsd = 85000.0;
        watch.twoRoomMaxPricePerM2Usd = 1950.0;
        return watch;
    }

    private static AdListing apartment(String title, int rooms, String size, String priceUsd, int photos) {
        AdListing ad = new AdListing();
        ad.adId = 1;
        ad.title = title;
        ad.category = "1010";
        ad.rooms = rooms;
        ad.sizeM2 = new BigDecimal(size);
        ad.priceUsd = new BigDecimal(priceUsd);
        ad.priceByn = ad.priceUsd.multiply(rate());
        ad.link = "https://re.kufar.by/vi/1";
        for (int i = 0; i < photos; i++) {
            ad.imagePaths.add("adim1/" + i + ".jpg");
        }
        return ad;
    }

    private static AdListing goods(String title, String priceByn) {
        AdListing ad = new AdListing();
        ad.title = title;
        ad.priceByn = new BigDecimal(priceByn);
        ad.priceUsd = new BigDecimal("10");
        return ad;
    }

    private static BigDecimal rate() {
        return new BigDecimal("3.04");
    }
}
