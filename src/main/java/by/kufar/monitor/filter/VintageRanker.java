package by.kufar.monitor.filter;

import by.kufar.monitor.config.WatchConfig;
import by.kufar.monitor.model.MatchResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class VintageRanker {
    private static final List<String> LUXURY = List.of(
            "люкс", "louis vuitton", "gucci", "chanel", "prada", "dior", "hermes", "hermès",
            "ysl", "saint laurent", "celine", "loewe", "bottega", "coach", "michael kors"
    );

    private VintageRanker() {
    }

    public static List<MatchResult> rank(WatchConfig watch, List<MatchResult> matches) {
        if (watch.priorityKeywords == null || watch.priorityKeywords.isEmpty()) {
            return matches;
        }
        List<MatchResult> ranked = new ArrayList<>(matches);
        ranked.sort(Comparator.comparingInt((MatchResult match) -> score(match)).reversed());
        return ranked;
    }

    public static List<MatchResult> pick(WatchConfig watch, List<MatchResult> matches, int limit) {
        if (watch.priorityKeywords == null || watch.priorityKeywords.isEmpty()) {
            return matches.size() <= limit ? matches : matches.subList(0, limit);
        }
        List<MatchResult> figurines = new ArrayList<>();
        List<MatchResult> jewelry = new ArrayList<>();
        List<MatchResult> bags = new ArrayList<>();
        List<MatchResult> dishes = new ArrayList<>();
        List<MatchResult> interior = new ArrayList<>();
        List<MatchResult> accessories = new ArrayList<>();
        for (MatchResult match : rank(watch, matches)) {
            switch (group(match)) {
                case "figurine" -> figurines.add(match);
                case "jewelry" -> jewelry.add(match);
                case "bag" -> bags.add(match);
                case "dish" -> dishes.add(match);
                case "interior" -> interior.add(match);
                default -> accessories.add(match);
            }
        }
        List<List<MatchResult>> buckets = List.of(figurines, bags, jewelry, dishes, interior, accessories);
        List<MatchResult> picked = new ArrayList<>();
        int index = 0;
        while (picked.size() < limit) {
            boolean added = false;
            for (List<MatchResult> bucket : buckets) {
                if (index < bucket.size() && picked.size() < limit) {
                    picked.add(bucket.get(index));
                    added = true;
                }
            }
            if (!added) {
                break;
            }
            index++;
        }
        return picked;
    }

    public static String group(MatchResult match) {
        String text = TextMatch.normalize(match.ad.text());
        if (containsAny(text, "посуд", "сервиз", "тарел", "чашк", "блюд", "кастрюл", "сковород", "утвар", "самовар", "чайник", "соусник", "салатник")) {
            return "dish";
        }
        if (containsAny(text, "интерьер", "ваза", "зеркал", "подсвечник", "шкатул", "картин", "конфетниц", "статуэт")
                && !containsAny(text, "статуэт", "фигурк")) {
            return "interior";
        }
        if (containsAny(text, "статуэт", "фигурк", "фарфор")) {
            return "figurine";
        }
        if (text.contains("брошь") || text.contains("брошк")
                || containsAny(text, "украшен", "колье", "серьг", "браслет", "кольц", "бижутер", "кулон", "бусы")) {
            return "jewelry";
        }
        if (containsAny(text, "сумк", "клатч", "ридикюл")) {
            return "bag";
        }
        return "accessory";
    }

    static int score(MatchResult match) {
        String text = TextMatch.normalize(match.ad.text());
        int score = 0;
        if (containsAny(text, "статуэт", "фигурк", "фарфор")) {
            score += 100;
        }
        if (containsAny(text, "сумк", "клатч", "ридикюл")) {
            score += 70;
            if (containsAny(text, LUXURY.toArray(String[]::new))) {
                score += 25;
            }
        }
        if (text.contains("брошь") || text.contains("брошк")) {
            score += 80;
        }
        if (containsAny(text, "украшен", "колье", "серьг", "браслет", "кольц", "бижутер", "кулон")) {
            score += 60;
        }
        if (containsAny(text, "посуд", "сервиз", "тарел", "чашк", "блюд", "кастрюл", "сковород", "утвар", "самовар", "чайник")) {
            score += 55;
        }
        if (containsAny(text, "интерьер", "ваза", "зеркал", "подсвечник", "шкатул", "картин")) {
            score += 45;
        }
        if (containsAny(text, "винтаж", "vintage", "антик", "ретро", "ссср")) {
            score += 20;
        }
        return score;
    }

    private static boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle.toLowerCase(Locale.ROOT).replace('ё', 'е'))) {
                return true;
            }
        }
        return false;
    }
}
