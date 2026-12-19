package by.kufar.monitor.filter;

import by.kufar.monitor.config.WatchConfig;
import by.kufar.monitor.model.AdListing;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClothesFilterTest {

    @Test
    void keepsNewGoodBrandAndRejectsWornMarketJunk() {
        WatchConfig watch = clothesWatch();

        AdListing branded = goods("Платье Zara новое", "Zara", "Новое", "45", 4);
        AdListing premium = goods("Пальто Massimo Dutti", "Massimo Dutti", "Б/у", "110", 5);
        premium.body = "Состояние отличное, носили мало";
        AdListing cheapNew = goods("Шерстяное пальто прямого кроя", "", "Новое", "40", 4);
        AdListing worn = goods("Джинсы поношенные", "", "Б/у", "15", 4);
        AdListing market = goods("Топ", "", "Б/у", "12", 4);
        AdListing replica = goods("Сумка в стиле Furla", "", "Новое", "30", 4);
        AdListing fewPhotos = goods("Кардиган Mango", "Mango", "Новое", "35", 1);
        AdListing stained = goods("Куртка Nike", "Nike", "Б/у", "40", 4);
        stained.body = "Есть пятно на рукаве, состояние отличное";
        AdListing glasses = goods("Очки для зрения готовые и под заказ", "", "Новое", "10", 4);
        AdListing cover = goods("Обложка для автодокументов кожаная", "", "Новое", "40", 4);
        AdListing usedWithoutCondition = goods("майка Nike оригинал", "Nike", "Б/у", "45", 4);
        usedWithoutCondition.body = "Размер M, цвет черный";
        AdListing lot = goods("Стильные майки, цена за лот", "", "Новое", "40", 4);
        AdListing frames = goods("оправы премиум Tommy Hilfiger", "Tommy Hilfiger", "Новое", "10", 4);
        AdListing pack = goods("Рубашки Panda новые 3 шт.", "Pinko", "Новое", "50", 4);
        AdListing cheapPremium = goods("Часы наручные Lacoste", "Lacoste", "Новое", "15", 4);
        AdListing turkey = goods("Худи Tommy Hilfiger Турция", "Tommy Hilfiger", "Новое", "40", 4);
        AdListing multi = goods("Барсетки / сумки (Lacoste, Prada, LV, Guess)", "", "Новое", "50", 4);
        AdListing cheapWatch = goods("Часы мужские Calvin Klein", "Calvin Klein", "Новое", "30", 4);
        AdListing showerGel = goods("MICHAEL KORS гель для душа", "Michael Kors", "Новое", "25", 4);
        AdListing fakeBag = goods("Сумка Coach", "Coach", "Новое", "50", 4);
        AdListing wrongBrand = goods("Трендовый свитер H&M", "Armani", "Новое", "50", 4);

        assertTrue(ClothesFilter.accepts(watch, branded));
        assertTrue(ClothesFilter.accepts(watch, premium));
        assertTrue(ClothesFilter.accepts(watch, cheapNew));
        assertTrue(ClothesFilter.accepts(watch, wrongBrand));
        assertFalse(ClothesFilter.accepts(watch, worn));
        assertFalse(ClothesFilter.accepts(watch, market));
        assertFalse(ClothesFilter.accepts(watch, replica));
        assertFalse(ClothesFilter.accepts(watch, fewPhotos));
        assertFalse(ClothesFilter.accepts(watch, stained));
        assertFalse(ClothesFilter.accepts(watch, glasses));
        assertFalse(ClothesFilter.accepts(watch, cover));
        assertFalse(ClothesFilter.accepts(watch, usedWithoutCondition));
        assertFalse(ClothesFilter.accepts(watch, lot));
        assertFalse(ClothesFilter.accepts(watch, frames));
        assertFalse(ClothesFilter.accepts(watch, pack));
        assertFalse(ClothesFilter.accepts(watch, cheapPremium));
        assertFalse(ClothesFilter.accepts(watch, turkey));
        assertFalse(ClothesFilter.accepts(watch, multi));
        assertFalse(ClothesFilter.accepts(watch, cheapWatch));
        assertFalse(ClothesFilter.accepts(watch, showerGel));
        assertFalse(ClothesFilter.accepts(watch, fakeBag));
    }

    private static WatchConfig clothesWatch() {
        WatchConfig watch = new WatchConfig();
        watch.qualityFilter = true;
        watch.minPriceByn = 10.0;
        watch.maxPriceByn = 50.0;
        watch.brandedMaxPriceByn = 80.0;
        watch.premiumMaxPriceByn = 120.0;
        watch.minPhotos = 3;
        return watch;
    }

    private static AdListing goods(String title, String brand, String condition, String price, int photos) {
        AdListing ad = new AdListing();
        ad.title = title;
        ad.brand = brand;
        ad.condition = condition;
        ad.priceByn = new BigDecimal(price);
        for (int i = 0; i < photos; i++) {
            ad.imagePaths.add("adim1/" + i + ".jpg");
        }
        return ad;
    }
}
