package by.kufar.monitor.filter;

import by.kufar.monitor.model.AdListing;
import by.kufar.monitor.model.MatchResult;
import org.junit.jupiter.api.Test;

import by.kufar.monitor.config.WatchConfig;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VintageRankerTest {

    @Test
    void ranksFigurinesBagsAndBroochesAboveGenericVintage() {
        int figurine = VintageRanker.score(match("Фарфоровая статуэтка"));
        int luxuryBag = VintageRanker.score(match("Сумка Gucci винтаж"));
        int brooch = VintageRanker.score(match("Брошь СССР"));
        int shirt = VintageRanker.score(match("Винтажная рубашка"));

        assertTrue(figurine > shirt);
        assertTrue(luxuryBag > shirt);
        assertTrue(brooch > shirt);
        assertTrue(luxuryBag > VintageRanker.score(match("Сумка без бренда")));
    }

    @Test
    void picksFigurinesJewelryBagsAndAccessoriesTogether() {
        WatchConfig watch = new WatchConfig();
        watch.priorityKeywords = List.of("статуэтка", "сумка", "брошь");
        List<MatchResult> picked = VintageRanker.pick(watch, List.of(
                match("Статуэтка фарфор"),
                match("Статуэтка девушка"),
                match("Статуэтка кошка"),
                match("Брошь винтаж"),
                match("Серьги винтаж"),
                match("Сумка кожаная винтаж"),
                match("Клатч винтаж"),
                match("Винтажный платок")
        ), 7);

        assertEquals(7, picked.size());
        assertTrue(picked.stream().anyMatch(item -> item.ad.title.contains("Статуэтка")));
        assertTrue(picked.stream().anyMatch(item -> item.ad.title.contains("Брошь") || item.ad.title.contains("Серьги")));
        assertTrue(picked.stream().anyMatch(item -> item.ad.title.contains("Сумка") || item.ad.title.contains("Клатч")));
        assertTrue(picked.stream().anyMatch(item -> item.ad.title.contains("платок")));
    }

    private static MatchResult match(String title) {
        AdListing ad = new AdListing();
        ad.title = title;
        return new MatchResult(ad, "Винтаж", false);
    }
}
