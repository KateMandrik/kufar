package by.kufar.monitor;

import by.kufar.monitor.config.AppConfig;
import by.kufar.monitor.config.ConfigLoader;
import by.kufar.monitor.config.EnvLoader;
import by.kufar.monitor.kufar.KufarClient;
import by.kufar.monitor.store.SeenAdStore;
import by.kufar.monitor.telegram.TelegramNotifier;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.logging.Logger;

public final class KufarMonitorApp {
    private static final Logger LOG = Logger.getLogger(KufarMonitorApp.class.getName());

    private KufarMonitorApp() {
    }

    public static void main(String[] args) throws Exception {
        boolean publishNow = Arrays.asList(args).contains("--publish-now");
        boolean once = publishNow || Arrays.asList(args).contains("--once");
        boolean dryRun = Arrays.asList(args).contains("--dry-run");
        Path configPath = Path.of(option(args, "--config", "config.json"));

        AppConfig config = ConfigLoader.load(configPath);
        Map<String, String> env = EnvLoader.load(Path.of(".env"));
        String token = dryRun ? env.getOrDefault("TELEGRAM_BOT_TOKEN", "") : EnvLoader.require(env, "TELEGRAM_BOT_TOKEN");
        String chatId = dryRun ? env.getOrDefault("TELEGRAM_CHAT_ID", "") : EnvLoader.require(env, "TELEGRAM_CHAT_ID");

        KufarClient kufarClient = new KufarClient(config);
        try (SeenAdStore store = new SeenAdStore(Path.of(config.databasePath))) {
            TelegramNotifier notifier = new TelegramNotifier(token, chatId, dryRun, kufarClient);
            LOG.info(dryRun ? "Запуск в режиме dry-run" : "Монитор Kufar запущен");
            new MonitorService(config, kufarClient, store, notifier, once, publishNow).run();
        }
    }

    private static String option(String[] args, String name, String fallback) {
        for (int i = 0; i < args.length - 1; i++) {
            if (name.equals(args[i])) {
                return args[i + 1];
            }
        }
        return fallback;
    }
}
