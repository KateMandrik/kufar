package by.kufar.monitor.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class EnvLoader {
    private EnvLoader() {
    }

    public static Map<String, String> load(Path envFile) throws IOException {
        Map<String, String> values = new HashMap<>();
        if (Files.exists(envFile)) {
            for (String line : Files.readAllLines(envFile, StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) {
                    continue;
                }
                int split = trimmed.indexOf('=');
                String key = trimmed.substring(0, split).trim();
                String value = trimmed.substring(split + 1).trim();
                if ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'"))) {
                    value = value.substring(1, value.length() - 1);
                }
                values.put(key, value);
            }
        }
        copyEnv(values, "TELEGRAM_BOT_TOKEN");
        copyEnv(values, "TELEGRAM_CHAT_ID");
        return values;
    }

    public static String require(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank() || value.contains("replace-with")) {
            throw new IllegalArgumentException("Задайте " + key + " в .env или переменных окружения");
        }
        return value;
    }

    private static void copyEnv(Map<String, String> values, String key) {
        String fromEnv = System.getenv(key);
        if (fromEnv != null && !fromEnv.isBlank()) {
            values.put(key, fromEnv);
        }
    }
}
