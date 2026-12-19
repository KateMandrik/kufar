package by.kufar.monitor.filter;

import by.kufar.monitor.model.AdListing;
import by.kufar.monitor.model.MatchResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApartmentSellerTest {

    @Test
    void prefersDirectOwnersOverDevelopers() {
        MatchResult owner = match(false, false, "Продам квартиру");
        MatchResult developer = match(true, true, "Квартира от застройщика");

        List<MatchResult> selected = ApartmentSeller.preferOwners(List.of(developer, owner));

        assertEquals(1, selected.size());
        assertEquals(owner, selected.get(0));
    }

    @Test
    void fallsBackToDevelopersWhenNoOwners() {
        MatchResult agency = match(true, false, "Агентство продаёт вторичку");
        MatchResult developer = match(true, true, "Дом от застройщика");

        List<MatchResult> selected = ApartmentSeller.preferOwners(List.of(agency, developer));

        assertEquals(1, selected.size());
        assertTrue(ApartmentSeller.isDeveloper(developer.ad));
        assertFalse(ApartmentSeller.isDeveloper(agency.ad));
        assertEquals(developer, selected.get(0));
    }

    private static MatchResult match(boolean company, boolean newBuilding, String title) {
        AdListing ad = new AdListing();
        ad.companyAd = company;
        ad.newBuilding = newBuilding;
        ad.title = title;
        return new MatchResult(ad, "Квартиры", true);
    }
}
