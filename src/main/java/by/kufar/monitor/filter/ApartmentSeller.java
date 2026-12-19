package by.kufar.monitor.filter;

import by.kufar.monitor.model.AdListing;
import by.kufar.monitor.model.MatchResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ApartmentSeller {
    private ApartmentSeller() {
    }

    public static boolean isDirectOwner(AdListing ad) {
        return ad != null && !ad.companyAd;
    }

    public static boolean isDeveloper(AdListing ad) {
        if (ad == null || !ad.companyAd) {
            return false;
        }
        if (ad.newBuilding) {
            return true;
        }
        String text = (ad.text() + " " + ad.sellerName).toLowerCase(Locale.ROOT).replace('ё', 'е');
        return text.contains("застройщик")
                || text.contains("от застройщика")
                || text.contains("новострой");
    }

    public static List<MatchResult> preferOwners(List<MatchResult> matches) {
        List<MatchResult> owners = new ArrayList<>();
        List<MatchResult> developers = new ArrayList<>();
        for (MatchResult match : matches) {
            if (isDirectOwner(match.ad)) {
                owners.add(match);
            } else if (isDeveloper(match.ad)) {
                developers.add(match);
            }
        }
        return owners.isEmpty() ? developers : owners;
    }
}
