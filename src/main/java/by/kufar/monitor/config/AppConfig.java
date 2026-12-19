package by.kufar.monitor.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AppConfig {
    public int pollIntervalMinutesMin = 15;
    public int pollIntervalMinutesMax = 30;
    public int requestDelaySecondsMin = 3;
    public int requestDelaySecondsMax = 7;
    public int pageSize = 30;
    public String userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    public String databasePath = "data/sent-ads.db";
    public boolean notifyOnFirstRun = false;
    public List<WatchConfig> watches = new ArrayList<>();

    public void validate() {
        if (pollIntervalMinutesMin <= 0 || pollIntervalMinutesMax < pollIntervalMinutesMin) {
            throw new IllegalArgumentException("Некорректный интервал опроса");
        }
        if (requestDelaySecondsMin < 0 || requestDelaySecondsMax < requestDelaySecondsMin) {
            throw new IllegalArgumentException("Некорректная пауза между запросами");
        }
        if (pageSize < 1 || pageSize > 100) {
            throw new IllegalArgumentException("pageSize должен быть от 1 до 100");
        }
        if (watches == null || watches.isEmpty()) {
            throw new IllegalArgumentException("В конфиге нет ни одного watch");
        }
        for (WatchConfig watch : watches) {
            watch.validate();
        }
    }
}
