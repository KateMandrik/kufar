package by.kufar.monitor.config;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigLoader {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ConfigLoader() {
    }

    public static AppConfig load(Path path) throws IOException {
        if (!Files.exists(path)) {
            throw new IOException("Не найден конфиг: " + path.toAbsolutePath()
                    + ". Скопируйте config.example.json в config.json");
        }
        AppConfig config = MAPPER.readValue(path.toFile(), AppConfig.class);
        config.validate();
        return config;
    }
}
