package by.kufar.monitor.kufar;

import by.kufar.monitor.model.AdListing;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdParserTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesMinorUnitsAndApartmentFields() throws Exception {
        String json = """
                {
                  "ad_id": 42,
                  "subject": "Квартира",
                  "ad_link": "https://re.kufar.by/vi/42",
                  "category": "1010",
                  "price_byn": "30421000",
                  "price_usd": "10000000",
                  "currency": "USD",
                  "images": [{"path": "adim1/a.jpg"}, {"path": "adim1/b.jpg"}],
                  "ad_parameters": [
                    {"p": "rooms", "v": "2", "vl": "2"},
                    {"p": "size", "v": 48.3, "vl": ""},
                    {"p": "floor", "v": [4], "vl": ["4"]},
                    {"p": "re_number_floors", "v": [8], "vl": ["8"]},
                    {"p": "region", "v": 7, "vl": "Минск"},
                    {"p": "area", "v": "28", "vl": "Октябрьский"},
                    {"p": "metro", "v": [36], "vl": ["Аэродромная"]}
                  ],
                  "account_parameters": [
                    {"p": "address", "v": "Игоря Лученка ул, 4, Минск", "vl": ""}
                  ]
                }
                """;

        AdListing ad = AdParser.parse(mapper.readTree(json));

        assertEquals(42, ad.adId);
        assertEquals(0, new BigDecimal("100000.00").compareTo(ad.priceUsd));
        assertEquals(0, new BigDecimal("304210.00").compareTo(ad.priceByn));
        assertEquals(2, ad.rooms);
        assertEquals(0, new BigDecimal("48.3").compareTo(ad.sizeM2));
        assertEquals("4", ad.floor);
        assertEquals("8", ad.floorsTotal);
        assertEquals("Игоря Лученка ул, 4, Минск", ad.address);
        assertEquals("Аэродромная", ad.metro);
        assertEquals(2, ad.photoCount());
        assertTrue(ad.firstImageUrl().contains("adim1/a.jpg"));
    }

    @Test
    void treatsStudioAsOneRoom() throws Exception {
        String json = """
                {"ad_id": 7, "ad_parameters": [{"p": "rooms", "v": "6", "vl": "Студия"}]}
                """;
        AdListing ad = AdParser.parse(mapper.readTree(json));
        assertEquals(1, ad.rooms);
    }

    @Test
    void readsBrandAndCondition() throws Exception {
        String json = """
                {"ad_id": 8, "ad_parameters": [
                  {"p": "women_clothes_brand", "v": "1", "vl": "Zara"},
                  {"p": "condition", "v": "2", "vl": "Новое"}
                ]}
                """;
        AdListing ad = AdParser.parse(mapper.readTree(json));
        assertEquals("Zara", ad.brand);
        assertEquals("Новое", ad.condition);
    }
}
