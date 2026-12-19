package by.kufar.monitor.filter;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class TextMatch {
    private static final Pattern SHARE = Pattern.compile(
            "(?iu)(дол[яиею]|долев\\p{L}*|\\b\\d\\s*/\\s*\\d\\b)");
    private static final Pattern ROOM_SALE = Pattern.compile(
            "(?iu)(?:^|[^\\p{L}])(?:комнат[аыуе]|комнату|продажа\\s+комнат)(?![\\p{L}])");
    private static final Pattern URGENT = Pattern.compile("(?iu)срочн");
    private static final Pattern BARGAIN = Pattern.compile("(?iu)(?<!\\p{L})торг(?:\\p{L}{0,3})?(?!\\p{L})");
    private static final Pattern TWO_ROOMS = Pattern.compile("(?iu)(евро\\s*двуш|двушк|2\\s*[- ]?\\s*комн|двухкомн)");
    private static final Pattern THREE_ROOMS = Pattern.compile("(?iu)(евро\\s*треш|трешк|трёшк|3\\s*[- ]?\\s*комн|трехкомн|трёхкомн)");
    private static final Pattern FOUR_ROOMS = Pattern.compile("(?iu)(4\\s*[- ]?\\s*комн|четырехкомн|четырёхкомн)");
    private static final Pattern CLEAN_SALE = Pattern.compile("(?iu)чист\\p{L}*\\s+продаж");

    private TextMatch() {
    }

    public static boolean containsAnyKeyword(String text, List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return true;
        }
        String haystack = normalize(text);
        for (String keyword : keywords) {
            if (keyword != null && !keyword.isBlank() && haystack.contains(normalize(keyword))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isShareOrRoom(String category, String text) {
        if ("1040".equals(category)) {
            return true;
        }
        String value = text == null ? "" : text;
        return SHARE.matcher(value).find() || ROOM_SALE.matcher(value).find();
    }

    public static boolean urgent(String text) {
        return URGENT.matcher(nullToEmpty(text)).find();
    }

    public static boolean bargain(String text) {
        return BARGAIN.matcher(nullToEmpty(text)).find();
    }

    public static boolean cleanSale(String text) {
        return CLEAN_SALE.matcher(nullToEmpty(text)).find();
    }

    public static Integer roomsFromTitle(String title, Integer apiRooms) {
        String value = nullToEmpty(title);
        if (FOUR_ROOMS.matcher(value).find()) {
            return Math.max(apiRooms == null ? 4 : apiRooms, 4);
        }
        if (THREE_ROOMS.matcher(value).find()) {
            return Math.max(apiRooms == null ? 3 : apiRooms, 3);
        }
        if (TWO_ROOMS.matcher(value).find()) {
            return Math.max(apiRooms == null ? 2 : apiRooms, 2);
        }
        return apiRooms;
    }

    public static String normalize(String text) {
        return nullToEmpty(text).toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    private static String nullToEmpty(String text) {
        return text == null ? "" : text;
    }
}
