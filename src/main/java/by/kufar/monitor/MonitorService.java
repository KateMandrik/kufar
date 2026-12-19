package by.kufar.monitor;

import by.kufar.monitor.config.AppConfig;
import by.kufar.monitor.config.WatchConfig;
import by.kufar.monitor.filter.ApartmentSeller;
import by.kufar.monitor.filter.ClothesFilter;
import by.kufar.monitor.filter.ListingFilter;
import by.kufar.monitor.filter.TextMatch;
import by.kufar.monitor.filter.VintageRanker;
import by.kufar.monitor.kufar.KufarClient;
import by.kufar.monitor.model.AdListing;
import by.kufar.monitor.model.MatchResult;
import by.kufar.monitor.store.SeenAdStore;
import by.kufar.monitor.telegram.TelegramNotifier;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MonitorService {
    private static final Logger LOG = Logger.getLogger(MonitorService.class.getName());

    private final AppConfig config;
    private final KufarClient kufarClient;
    private final SeenAdStore store;
    private final TelegramNotifier notifier;
    private final boolean once;
    private final boolean publishNow;

    public MonitorService(AppConfig config, KufarClient kufarClient, SeenAdStore store,
                          TelegramNotifier notifier, boolean once, boolean publishNow) {
        this.config = config;
        this.kufarClient = kufarClient;
        this.store = store;
        this.notifier = notifier;
        this.once = once;
        this.publishNow = publishNow;
    }

    public void run() throws InterruptedException {
        while (true) {
            try {
                runCycle();
            } catch (Exception ex) {
                LOG.log(Level.SEVERE, "Цикл проверки завершился с ошибкой", ex);
            }
            if (once) {
                return;
            }
            int minutes = random(config.pollIntervalMinutesMin, config.pollIntervalMinutesMax);
            LOG.info("Следующая проверка через " + minutes + " мин");
            Thread.sleep(minutes * 60_000L);
        }
    }

    void runCycle() throws Exception {
        BigDecimal usdRate = kufarClient.usdRate();
        LOG.info("Курс НБРБ USD: " + usdRate);
        for (WatchConfig watch : config.watches) {
            if (!watch.enabled) {
                continue;
            }
            processWatch(watch, usdRate);
        }
    }

    private void processWatch(WatchConfig watch, BigDecimal usdRate) throws Exception {
        boolean seedOnly = !publishNow && !config.notifyOnFirstRun && !store.isSeeded(watch.id);
        if (seedOnly) {
            List<AdListing> ads = collect(watch, usdRate, null);
            for (AdListing ad : ads) {
                store.markSeen(watch.id, ad.adId, false);
            }
            store.markSeeded(watch.id);
            LOG.info(watch.name + ": первый запуск, текущие объявления сохранены без отправки");
            return;
        }

        List<MatchResult> selected = watch.isApartment()
                ? selectApartments(watch, usdRate)
                : evaluate(watch, collect(watch, usdRate, null), usdRate);
        if (watch.qualityFilter) {
            selected = new ArrayList<>(selected);
            selected.sort((left, right) -> Integer.compare(
                    ClothesFilter.score(right.ad), ClothesFilter.score(left.ad)));
        }
        if (watch.priorityKeywords != null && !watch.priorityKeywords.isEmpty()) {
            selected = VintageRanker.pick(watch, selected, watch.postLimit());
        } else if (selected.size() > watch.postLimit()) {
            selected = selected.subList(0, watch.postLimit());
        }

        publishChunks(watch, selected);
        if (!store.isSeeded(watch.id)) {
            store.markSeeded(watch.id);
        }
    }

    private List<MatchResult> selectApartments(WatchConfig watch, BigDecimal usdRate) throws Exception {
        List<MatchResult> owners = evaluate(watch, collect(watch, usdRate, "0"), usdRate).stream()
                .filter(match -> ApartmentSeller.isDirectOwner(match.ad))
                .toList();
        if (!owners.isEmpty()) {
            LOG.info(watch.name + ": найдены объявления прямых владельцев: " + owners.size());
            return owners;
        }
        LOG.info(watch.name + ": прямых владельцев нет, берём застройщиков");
        return evaluate(watch, collect(watch, usdRate, "1"), usdRate).stream()
                .filter(match -> ApartmentSeller.isDeveloper(match.ad))
                .toList();
    }

    private List<MatchResult> evaluate(WatchConfig watch, List<AdListing> ads, BigDecimal usdRate) throws Exception {
        LOG.info(watch.name + ": получено " + ads.size() + " объявлений");
        List<MatchResult> matches = new ArrayList<>();
        for (AdListing ad : ads) {
            if (!publishNow && store.isSeen(watch.id, ad.adId)) {
                continue;
            }
            try {
                if (needsDetails(watch, ad, usdRate)) {
                    kufarClient.enrich(ad);
                }
                Optional<MatchResult> match = ListingFilter.match(watch, ad, usdRate);
                if (match.isPresent() && match.get().ad.firstImageUrl() == null) {
                    store.markSeen(watch.id, ad.adId, false);
                    continue;
                }
                if (match.isPresent()) {
                    matches.add(match.get());
                    if (matches.size() >= candidateLimit(watch)) {
                        break;
                    }
                } else {
                    store.markSeen(watch.id, ad.adId, false);
                }
            } catch (Exception ex) {
                LOG.log(Level.WARNING, "Не обработано объявление " + ad.adId, ex);
            }
        }
        return matches;
    }

    private void publishChunks(WatchConfig watch, List<MatchResult> matches) throws Exception {
        if (matches.isEmpty()) {
            LOG.info(watch.name + ": подходящих объявлений нет");
            return;
        }
        int limit = watch.postLimit();
        List<MatchResult> chunk = matches.subList(0, Math.min(limit, matches.size()));
        notifier.sendDigest(watch.name, chunk);
        for (MatchResult match : chunk) {
            store.markSeen(watch.id, match.ad.adId, true);
        }
        LOG.info(watch.name + ": отправлено " + chunk.size());
    }

    private List<AdListing> collect(WatchConfig watch, BigDecimal usdRate, String companyFilter) throws Exception {
        Map<Long, AdListing> unique = new LinkedHashMap<>();
        for (Map<String, String> query : queries(watch, usdRate, companyFilter)) {
            String cursor = null;
            for (int page = 0; page < watch.pages; page++) {
                Map<String, String> params = new LinkedHashMap<>(query);
                if (cursor != null) {
                    params.put("cursor", cursor);
                }
                KufarClient.SearchPage result = kufarClient.searchPage(params);
                for (AdListing ad : result.ads()) {
                    unique.putIfAbsent(ad.adId, ad);
                }
                cursor = result.nextCursor();
                if (cursor == null || result.ads().isEmpty()) {
                    break;
                }
                if (enoughTitleMatches(watch, unique)) {
                    return new ArrayList<>(unique.values());
                }
            }
            if (enoughTitleMatches(watch, unique)) {
                break;
            }
        }
        List<AdListing> ads = new ArrayList<>(unique.values());
        if (!watch.qualityFilter) {
            return ads;
        }
        ads = interleaveByCategory(ads);
        ads.sort((left, right) -> {
            int brand = Integer.compare(ClothesFilter.tierRank(right), ClothesFilter.tierRank(left));
            if (brand != 0) {
                return brand;
            }
            return Boolean.compare(ClothesFilter.isNew(right), ClothesFilter.isNew(left));
        });
        return ads;
    }

    private static List<AdListing> interleaveByCategory(List<AdListing> ads) {
        Map<String, List<AdListing>> buckets = new LinkedHashMap<>();
        for (AdListing ad : ads) {
            buckets.computeIfAbsent(ad.category == null ? "" : ad.category, key -> new ArrayList<>()).add(ad);
        }
        List<AdListing> mixed = new ArrayList<>();
        int index = 0;
        boolean added = true;
        while (added) {
            added = false;
            for (List<AdListing> bucket : buckets.values()) {
                if (index < bucket.size()) {
                    mixed.add(bucket.get(index));
                    added = true;
                }
            }
            index++;
        }
        return mixed;
    }

    private boolean enoughTitleMatches(WatchConfig watch, Map<Long, AdListing> ads) {
        if (watch.isApartment()) {
            return false;
        }
        if (watch.qualityFilter) {
            return false;
        }
        if (watch.keywords == null || watch.keywords.isEmpty()) {
            return false;
        }
        List<AdListing> hits = ads.values().stream()
                .filter(ad -> ad.priceByn != null && watch.maxPriceByn != null
                        && ad.priceByn.compareTo(BigDecimal.valueOf(watch.maxPriceByn)) <= 0)
                .filter(ad -> TextMatch.containsAnyKeyword(ad.title + "\n" + ad.brand, watch.keywords))
                .toList();
        if (watch.priorityKeywords != null && !watch.priorityKeywords.isEmpty()) {
            long figurines = hits.stream().filter(ad -> vintageGroup(ad).equals("figurine")).count();
            long jewelry = hits.stream().filter(ad -> vintageGroup(ad).equals("jewelry")).count();
            long bags = hits.stream().filter(ad -> vintageGroup(ad).equals("bag")).count();
            long dishes = hits.stream().filter(ad -> vintageGroup(ad).equals("dish")).count();
            long interior = hits.stream().filter(ad -> vintageGroup(ad).equals("interior")).count();
            long accessories = hits.stream().filter(ad -> vintageGroup(ad).equals("accessory")).count();
            return figurines >= 1 && jewelry >= 1 && bags >= 1 && dishes >= 1 && interior >= 1 && accessories >= 1;
        }
        return hits.size() >= candidateLimit(watch);
    }

    private int candidateLimit(WatchConfig watch) {
        if (watch.qualityFilter) {
            return Math.max(watch.postLimit() * 3, 18);
        }
        if (watch.priorityKeywords != null && !watch.priorityKeywords.isEmpty()) {
            return 400;
        }
        return watch.postLimit();
    }

    private static String vintageGroup(AdListing ad) {
        MatchResult match = new MatchResult(ad, "", false);
        return VintageRanker.group(match);
    }

    private List<Map<String, String>> queries(WatchConfig watch, BigDecimal usdRate, String companyFilter) {
        List<Map<String, String>> queries = new ArrayList<>();
        if (watch.isApartment()) {
            Map<String, String> params = baseParams();
            params.put("cat", String.valueOf(watch.categories.get(0)));
            params.put("typ", watch.dealType == null ? "sell" : watch.dealType);
            if (watch.region != null) {
                params.put("rgn", String.valueOf(watch.region));
            }
            if (companyFilter != null) {
                params.put("cmp", companyFilter);
            }
            params.put("cur", "USD");
            if (watch.maxPriceUsd != null && usdRate != null) {
                long maxKopecks = BigDecimal.valueOf(watch.maxPriceUsd)
                        .multiply(usdRate)
                        .multiply(BigDecimal.valueOf(100))
                        .setScale(0, RoundingMode.UP)
                        .longValue();
                params.put("prc", "r:0," + maxKopecks);
            }
            queries.add(params);
            return queries;
        }

        if (watch.freeOnly) {
            Map<String, String> params = baseParams();
            params.put("typ", "sell");
            params.put("cur", "BYR");
            params.put("prc", "r:0,0");
            queries.add(params);
            return queries;
        }

        if (watch.qualityFilter) {
            double searchMax = watch.premiumMaxPriceByn != null ? watch.premiumMaxPriceByn
                    : watch.brandedMaxPriceByn != null ? watch.brandedMaxPriceByn
                    : watch.maxPriceByn;
            List<String> brands = watch.brandQueries == null ? List.of() : watch.brandQueries.stream()
                    .filter(brand -> brand != null && !brand.isBlank())
                    .toList();
            for (Integer category : watch.categories) {
                queries.add(goodsParams(category, watch.minPriceByn, watch.maxPriceByn, null, "2"));
                for (String brand : brands) {
                    queries.add(goodsParams(category, watch.minPriceByn, searchMax, brand, null));
                }
            }
            return queries;
        }

        List<String> keywords = watch.keywords == null ? List.of() : watch.keywords.stream()
                .filter(keyword -> keyword != null && !keyword.isBlank())
                .toList();
        for (Integer category : watch.categories) {
            if (keywords.isEmpty()) {
                queries.add(goodsParams(category, watch.minPriceByn, watch.maxPriceByn, null, null));
            } else {
                for (String keyword : keywords) {
                    queries.add(goodsParams(category, watch.minPriceByn, watch.maxPriceByn, keyword, null));
                }
            }
        }
        return queries;
    }

    private Map<String, String> goodsParams(int category, Double minPriceByn, Double maxPriceByn,
                                            String keyword, String condition) {
        Map<String, String> params = baseParams();
        params.put("cat", String.valueOf(category));
        params.put("cur", "BYR");
        if (keyword != null) {
            params.put("query", keyword);
        }
        if (condition != null) {
            params.put("cnd", condition);
        }
        if (maxPriceByn != null) {
            long minKopecks = minPriceByn == null ? 0
                    : BigDecimal.valueOf(minPriceByn).multiply(BigDecimal.valueOf(100)).longValue();
            long maxKopecks = BigDecimal.valueOf(maxPriceByn).multiply(BigDecimal.valueOf(100)).longValue();
            params.put("prc", "r:" + minKopecks + "," + maxKopecks);
        }
        return params;
    }

    private Map<String, String> baseParams() {
        Map<String, String> params = KufarClient.params();
        params.put("size", String.valueOf(config.pageSize));
        params.put("sort", "lst.d");
        return params;
    }

    private boolean needsDetails(WatchConfig watch, AdListing ad, BigDecimal usdRate) {
        if (watch.isApartment()) {
            return ListingFilter.apartmentNeedsDetails(watch, ad, usdRate);
        }
        return ClothesFilter.needsDetails(watch, ad);
    }

    private static int random(int min, int max) {
        return min == max ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
    }
}
