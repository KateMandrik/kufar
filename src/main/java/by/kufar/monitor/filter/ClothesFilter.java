package by.kufar.monitor.filter;

import by.kufar.monitor.config.WatchConfig;
import by.kufar.monitor.model.AdListing;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

public final class ClothesFilter {
    private static final List<String> PREMIUM = List.of(
            "massimo dutti", "cos", "other stories", "lacoste", "tommy hilfiger", "calvin klein",
            "louis vuitton", "prada", "gucci", "chanel", "dior", "armani", "lv",
            "michael kors", "coach", "furla", "pinko", "marella", "max mara", "max and co", "max co",
            "pennyblack", "hugo boss", "boss", "gant", "barbour", "woolrich", "marc o polo", "marc opolo",
            "ecco", "timberland", "clarks", "geox", "north face", "patagonia", "columbia", "coccinelle",
            "tous", "ralph lauren", "polo ralph", "boggi", "weekend max"
    );
    private static final List<String> GOOD = List.of(
            "zara", "mango", "uniqlo", "h and m", "hm", "reserved", "mohito", "levi", "lee", "wrangler",
            "nike", "adidas", "puma", "new balance", "reebok", "asics", "oysho", "intimissimi",
            "calzedonia", "benetton", "esprit", "s oliver", "tom tailor", "marks spencer", "guess",
            "diesel", "replay", "g star", "columbia"
    );
    private static final List<String> JUNK = List.of(
            "поношен", "ношенн", "следы носки", "катыш", "пятн", "дыр", "затяж", "выгорел", "выцвет",
            "рван", "дефект", "брак", "потерт", "застиран", "растянут", "убит", "хлам", "секонд",
            "second hand", "second-hand", "на вес", "оптом", "пакетом", "мешок", "мешком", "лот ",
            "распродажа остатков", "чулк", "колгот", "носк", "трус", "бюстгальтер",
            "за лот", "цена за лот", "лотом", "вдв", "оправ", "оптик", " шт", "шт.", "турция"
    );
    private static final List<String> REPLICA = List.of(
            "реплик", "копия", "в стиле", "люкс копия", "не оригинал", "под бренд", "aaa"
    );
    private static final List<String> BAD_USED = List.of(
            "состояние среднее", "есть следы", "заметные следы", "б/у много", "сильно б/у"
    );
    private static final List<String> GOOD_USED = List.of(
            "отличн", "идеальн", "как нов", "1 раз", "один раз", "с биркой", "почти не нос"
    );
    private static final List<String> WEARABLE = List.of(
            "плать", "брюк", "джинс", "куртк", "пальто", "юбк", "свитер", "рубаш", "блуз", "жакет",
            "кардиган", "худи", "толстов", "футбол", "шорт", "комбинезон", "сарафан", "пиджак",
            "жилет", "пуховик", "ветров", "бомбер", "тренч", "костюм", "леггинс", "лосин", "топ",
            "майк", "водолаз", "джемпер", "кофт", "штаны", "брюки", "сумк", "клатч", "ремень", "ремн",
            "шарф", "платок", "перчат", "шапк", "берет", "солнцезащит", "кроссов", "ботин", "туфл",
            "сапог", "босонож", "лофер", "кеды", "час", "галстук", "кепк", "бейсбол", "браслет",
            "кошел", "портмоне", "зонт", "поло"
    );

    private ClothesFilter() {
    }

    public static boolean accepts(WatchConfig watch, AdListing ad) {
        if (!preliminary(watch, ad)) {
            return false;
        }
        String text = TextMatch.normalize(ad.text());
        if (containsAny(text, JUNK) || containsAny(text, REPLICA) || containsAny(text, BAD_USED)) {
            return false;
        }
        BrandTier tier = tier(ad);
        if (tier == BrandTier.NONE) {
            return isNew(ad);
        }
        if (!isNew(ad) && !containsAny(text, GOOD_USED)) {
            return false;
        }
        return true;
    }

    public static boolean preliminary(WatchConfig watch, AdListing ad) {
        if (ad.priceByn == null) {
            return false;
        }
        BigDecimal min = BigDecimal.valueOf(watch.minPriceByn == null ? 10 : watch.minPriceByn);
        if (ad.priceByn.compareTo(min) < 0) {
            return false;
        }
        int minPhotos = watch.minPhotos == null ? 3 : watch.minPhotos;
        if (ad.photoCount() < minPhotos) {
            return false;
        }
        String text = TextMatch.normalize(ad.title + "\n" + ad.bodyShort + "\n" + ad.brand);
        if (containsAny(text, JUNK) || containsAny(text, REPLICA)) {
            return false;
        }
        BrandTier tier = tier(ad);
        BigDecimal cap = cap(watch, tier);
        if (ad.priceByn.compareTo(cap) > 0) {
            return false;
        }
        if (tier == BrandTier.PREMIUM && ad.priceByn.compareTo(BigDecimal.valueOf(35)) < 0) {
            return false;
        }
        if (brandHits(ad) >= 2) {
            return false;
        }
        if (tier == BrandTier.PREMIUM && text.contains("час")
                && ad.priceByn.compareTo(BigDecimal.valueOf(60)) < 0) {
            return false;
        }
        if (tier == BrandTier.PREMIUM && containsAny(text, List.of("сумк", "кошел", "клатч", "барсет"))
                && ad.priceByn.compareTo(BigDecimal.valueOf(70)) < 0) {
            return false;
        }
        if (tier == BrandTier.NONE && !isNew(ad)) {
            return false;
        }
        if (tier == BrandTier.NONE && brandText(ad.title).split(" ").length < 3) {
            return false;
        }
        if (!containsAny(text, WEARABLE)) {
            return false;
        }
        return true;
    }

    public static boolean needsDetails(WatchConfig watch, AdListing ad) {
        return watch.qualityFilter && preliminary(watch, ad) && !isNew(ad)
                && (ad.body == null || ad.body.isBlank());
    }

    public static int score(AdListing ad) {
        int score = 0;
        BrandTier tier = tier(ad);
        if (tier == BrandTier.PREMIUM) {
            score += 40;
        } else if (tier == BrandTier.GOOD) {
            score += 25;
        }
        if (isNew(ad)) {
            score += 30;
        }
        String text = TextMatch.normalize(ad.text());
        if (containsAny(text, GOOD_USED)) {
            score += 12;
        }
        if (containsAny(text, List.of("скидк", "распродаж", "цена снижена", "уценк"))) {
            score += 10;
        }
        score += Math.min(ad.photoCount(), 8);
        if (ad.priceByn != null) {
            score -= ad.priceByn.intValue() / 15;
        }
        return score;
    }

    public static boolean isNew(AdListing ad) {
        String condition = TextMatch.normalize(ad.condition);
        return condition.contains("нов");
    }

    private static int brandHits(AdListing ad) {
        String haystack = brandText(ad.title);
        int hits = 0;
        for (String brand : PREMIUM) {
            if (containsBrand(haystack, List.of(brand))) {
                hits++;
            }
        }
        for (String brand : GOOD) {
            if (containsBrand(haystack, List.of(brand))) {
                hits++;
            }
        }
        return hits;
    }

    public static int tierRank(AdListing ad) {
        return switch (tier(ad)) {
            case PREMIUM -> 2;
            case GOOD -> 1;
            case NONE -> 0;
        };
    }

    static BrandTier tier(AdListing ad) {
        BrandTier fromTitle = tierOf(brandText(ad.title));
        if (fromTitle != BrandTier.NONE) {
            return fromTitle;
        }
        return tierOf(brandText(ad.brand));
    }

    private static BrandTier tierOf(String haystack) {
        if (containsBrand(haystack, PREMIUM)) {
            return BrandTier.PREMIUM;
        }
        if (containsBrand(haystack, GOOD)) {
            return BrandTier.GOOD;
        }
        return BrandTier.NONE;
    }

    private static BigDecimal cap(WatchConfig watch, BrandTier tier) {
        if (tier == BrandTier.PREMIUM) {
            return BigDecimal.valueOf(watch.premiumMaxPriceByn == null ? 120 : watch.premiumMaxPriceByn);
        }
        if (tier == BrandTier.GOOD) {
            return BigDecimal.valueOf(watch.brandedMaxPriceByn == null ? 80 : watch.brandedMaxPriceByn);
        }
        return BigDecimal.valueOf(watch.maxPriceByn == null ? 50 : watch.maxPriceByn);
    }

    private static boolean containsBrand(String haystack, List<String> brands) {
        String padded = " " + haystack + " ";
        for (String brand : brands) {
            String needle = brandText(brand);
            if (!needle.isBlank() && padded.contains(" " + needle + " ")) {
                return true;
            }
        }
        return false;
    }

    private static String brandText(String value) {
        String normalized = TextMatch.normalize(value)
                .replace("®", " ")
                .replace("&", " and ")
                .replace("'", "")
                .replace("’", "");
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == ' ') {
                text.append(ch);
            } else {
                text.append(' ');
            }
        }
        return text.toString().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static boolean containsAny(String text, List<String> needles) {
        for (String needle : needles) {
            if (text.contains(TextMatch.normalize(needle))) {
                return true;
            }
        }
        return false;
    }

    enum BrandTier {
        PREMIUM, GOOD, NONE
    }
}
