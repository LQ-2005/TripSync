package edu.cst3492.tripsync.geography;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cst3492.tripsync.shared.ApiException;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Offline checks of the AMap POI search and driving route response parsing. The samples follow the
 * documented shape, including empty AMap fields returned as arrays instead of strings.
 */
class PlacesServiceTest {

    private static JsonObject json(String text) {
        try (JsonReader reader = Json.createReader(new StringReader(text))) {
            return reader.readObject();
        }
    }

    @Test
    @DisplayName("AMap POI search maps name, address, place id, GCJ-02 location, hours and photo")
    void parsesPlace() {
        JsonObject root = json("""
                {"status":"1","info":"OK","infocode":"10000","count":"2","pois":[
                  {"id":"B000A7BD6C","name":"黔灵山公园","address":"枣山路187号","location":"106.693368,26.574923",
                   "business":{"opentime_week":"06:30-22:00","opentime_today":"06:30-22:00"},
                   "photos":[{"title":"黔灵山公园","url":"https://store.is.autonavi.com/showpic/1"}]},
                  {"id":"B000A83M61","name":"甲秀楼","address":[],"location":"106.716962,26.564657",
                   "business":[],"photos":[]}
                ]}
                """);

        List<GeographyViews.Place> places = PlacesService.parseSearch(root);

        assertEquals(2, places.size());
        GeographyViews.Place park = places.get(0);
        assertEquals("黔灵山公园", park.name);
        assertEquals("枣山路187号", park.address);
        assertEquals("B000A7BD6C", park.placeId);
        assertEquals(26.574923, park.latitude, 0.000001);
        assertEquals(106.693368, park.longitude, 0.000001);
        assertEquals("06:30-22:00", park.hours.get(0));
        assertEquals("https://store.is.autonavi.com/showpic/1", park.image);
        assertEquals("AMAP", park.source);

        GeographyViews.Place tower = places.get(1);
        assertEquals("甲秀楼", tower.name);
        assertNull(tower.address);
        assertNull(tower.hours);
        assertNull(tower.image);
        assertEquals(26.564657, tower.latitude, 0.000001);
    }

    @Test
    @DisplayName("AMap failure status or missing pois becomes an unavailable error or an empty list")
    void searchFailureAndEmpty() {
        ApiException failure = assertThrows(ApiException.class,
                () -> PlacesService.parseSearch(json("{\"status\":\"0\",\"info\":\"INVALID_USER_KEY\"}")));
        assertEquals(503, failure.status());
        assertEquals("PLACES_UNAVAILABLE", failure.code());

        assertTrue(PlacesService.parseSearch(json("{\"status\":\"1\",\"pois\":[]}")).isEmpty());
        assertTrue(PlacesService.parseSearch(json("{\"status\":\"1\"}")).isEmpty());
    }

    @Test
    @DisplayName("AMap driving duration in seconds becomes whole minutes and bad responses become null")
    void parsesRouteMinutes() {
        assertEquals(45, PlacesService.parseRouteMinutes(
                json("{\"status\":\"1\",\"route\":{\"paths\":[{\"distance\":\"27558\",\"duration\":\"2644\"}]}}")));
        assertEquals(10, PlacesService.parseRouteMinutes(
                json("{\"status\":\"1\",\"route\":{\"paths\":[{\"duration\":600}]}}")));
        assertNull(PlacesService.parseRouteMinutes(
                json("{\"status\":\"0\",\"info\":\"INVALID_USER_KEY\"}")));
        assertNull(PlacesService.parseRouteMinutes(
                json("{\"status\":\"1\",\"route\":{\"paths\":[]}}")));
        assertNull(PlacesService.parseRouteMinutes(json("{\"status\":\"1\"}")));
    }
}
