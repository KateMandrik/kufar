package by.kufar.monitor.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class MatchResult {
    public final AdListing ad;
    public final String watchName;
    public final boolean apartment;
    public BigDecimal priceUsd;
    public BigDecimal pricePerM2Usd;
    public Integer rooms;
    public final List<String> flags = new ArrayList<>();

    public MatchResult(AdListing ad, String watchName, boolean apartment) {
        this.ad = ad;
        this.watchName = watchName;
        this.apartment = apartment;
    }
}
