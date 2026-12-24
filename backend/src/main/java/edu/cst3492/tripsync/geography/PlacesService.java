package edu.cst3492.tripsync.geography;

import edu.cst3492.tripsync.itinerary.ItineraryService;
import edu.cst3492.tripsync.itinerary.OccurrenceEntity;
import edu.cst3492.tripsync.proposal.ProposalEntity;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.trip.TripEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * M11 place lookup, route estimates and the daily map for the China-only scenario.
 *
 * <p>AMap (高德开放平台) Web Service APIs are used only when {@code tripsync.amap.key} is configured:
 * POI search 2.0 ({@code /v5/place/text}) for places and driving directions
 * ({@code /v3/direction/driving}) for route minutes. Without a key the lookup answers 503 and the
 * client keeps manual entry; route estimates fall back to the labelled A4 rules and the map keeps
 * unlocated activities in the ordered list. Coordinates are GCJ-02 as returned by AMap. External
 * calls never run inside a trip write transaction.
 */
@ApplicationScoped
public class PlacesService {

    private static final Duration TIMEOUT = Duration.ofSeconds(6);
    private static final String UNAVAILABLE_MESSAGE =
            "The place service is not available; enter the location manually.";

    @PersistenceContext
    private EntityManager em;

    @Inject
    private ItineraryService itinerary;

    /**
     * Read on demand rather than injected: an environment variable defined as the empty string is
     * rejected by the built-in converter, and an absent key is a supported configuration.
     */
    private String amapKey() {
        return ConfigProvider.getConfig().getOptionalValue("tripsync.amap.key", String.class)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .orElse("");
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    public boolean configured() {
        return !amapKey().isEmpty();
    }

    public List<GeographyViews.Place> search(String query) {
        if (query == null || query.isBlank()) {
            throw ApiException.badRequest("QUERY_REQUIRED", "Provide a place to search for.", "q");
        }
        if (!configured()) {
            throw ApiException.unavailable("PLACES_UNAVAILABLE",
                    "Place lookup is not configured; enter the location manually.");
        }
        try {
            String url = "https://restapi.amap.com/v5/place/text?key=" + encode(amapKey())
                    + "&keywords=" + encode(query.trim())
                    + "&page_size=8&show_fields=business,photos";
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw ApiException.unavailable("PLACES_UNAVAILABLE", UNAVAILABLE_MESSAGE);
            }
            try (JsonReader reader = Json.createReader(new StringReader(response.body()))) {
                return parseSearch(reader.readObject());
            }
        } catch (ApiException failure) {
            throw failure;
        } catch (Exception failure) {
            throw ApiException.unavailable("PLACES_UNAVAILABLE", UNAVAILABLE_MESSAGE);
        }
    }

    /** Parse an AMap POI 2.0 text search response. Empty AMap fields may be arrays instead of strings. */
    static List<GeographyViews.Place> parseSearch(JsonObject root) {
        if (root == null || !"1".equals(text(root, "status"))) {
            throw ApiException.unavailable("PLACES_UNAVAILABLE", UNAVAILABLE_MESSAGE);
        }
        List<GeographyViews.Place> places = new ArrayList<>();
        JsonValue pois = root.get("pois");
        if (pois == null || pois.getValueType() != JsonValue.ValueType.ARRAY) {
            return places;
        }
        for (JsonValue value : pois.asJsonArray()) {
            if (value.getValueType() == JsonValue.ValueType.OBJECT) {
                GeographyViews.Place place = fromAmap(value.asJsonObject());
                if (place != null) {
                    places.add(place);
                }
            }
        }
        return places;
    }

    private static GeographyViews.Place fromAmap(JsonObject row) {
        String name = text(row, "name");
        if (name == null) {
            return null;
        }
        GeographyViews.Place place = new GeographyViews.Place();
        place.name = name;
        place.address = text(row, "address");
        place.placeId = text(row, "id");
        String location = text(row, "location");
        if (location != null) {
            String[] parts = location.split(",");
            if (parts.length == 2) {
                try {
                    place.longitude = Double.valueOf(parts[0].trim());
                    place.latitude = Double.valueOf(parts[1].trim());
                } catch (NumberFormatException ignored) {
                    // Keep the place without coordinates; the client can still fill the name and address.
                }
            }
        }
        JsonValue businessValue = row.get("business");
        if (businessValue != null && businessValue.getValueType() == JsonValue.ValueType.OBJECT) {
            JsonObject business = businessValue.asJsonObject();
            String hours = text(business, "opentime_week");
            if (hours == null) {
                hours = text(business, "opentime_today");
            }
            if (hours != null) {
                place.hours = new ArrayList<>();
                place.hours.add(hours);
            }
        }
        JsonValue photosValue = row.get("photos");
        if (photosValue != null && photosValue.getValueType() == JsonValue.ValueType.ARRAY) {
            for (JsonValue photo : photosValue.asJsonArray()) {
                if (photo.getValueType() == JsonValue.ValueType.OBJECT) {
                    String image = text(photo.asJsonObject(), "url");
                    if (image != null) {
                        place.image = image;
                        break;
                    }
                }
            }
        }
        place.source = "AMAP";
        return place;
    }

    /** Estimate the transfer between two endpoints. Never throws when the route service fails. */
    public GeographyViews.Estimate estimate(long tripId, Long fromCity, String fromPlace,
                                            Long toCity, String toPlace) {
        ProposalEntity from = findProposal(tripId, fromCity, fromPlace);
        ProposalEntity to = findProposal(tripId, toCity, toPlace);
        BigDecimal fromLat = from == null ? null : from.latitude;
        BigDecimal fromLon = from == null ? null : from.longitude;
        BigDecimal toLat = to == null ? null : to.latitude;
        BigDecimal toLon = to == null ? null : to.longitude;

        if (configured() && fromLat != null && fromLon != null && toLat != null && toLon != null) {
            Integer minutes = routeMinutes(fromLat.doubleValue(), fromLon.doubleValue(),
                    toLat.doubleValue(), toLon.doubleValue());
            if (minutes != null) {
                GeographyViews.Estimate estimate = new GeographyViews.Estimate();
                estimate.minutes = minutes;
                estimate.source = TransferEstimator.Source.ROUTE.name();
                estimate.manualCheck = false;
                return estimate;
            }
        }
        TransferEstimator.Estimate fallback = TransferEstimator.estimate(fromPlace, fromCity, fromLat, fromLon,
                toPlace, toCity, toLat, toLon);
        GeographyViews.Estimate estimate = new GeographyViews.Estimate();
        estimate.minutes = fallback.minutes();
        estimate.source = fallback.source().name();
        estimate.manualCheck = fallback.manualCheck();
        return estimate;
    }

    private Integer routeMinutes(double fromLat, double fromLon, double toLat, double toLon) {
        try {
            String url = "https://restapi.amap.com/v3/direction/driving?key=" + encode(amapKey())
                    + "&origin=" + coordinate(fromLon) + "," + coordinate(fromLat)
                    + "&destination=" + coordinate(toLon) + "," + coordinate(toLat)
                    + "&strategy=0&extensions=base";
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                return null;
            }
            try (JsonReader reader = Json.createReader(new StringReader(response.body()))) {
                return parseRouteMinutes(reader.readObject());
            }
        } catch (Exception ignored) {
            // Fall through to the labelled estimate.
        }
        return null;
    }

    /** Parse an AMap driving directions response into whole minutes; null when unusable. */
    static Integer parseRouteMinutes(JsonObject root) {
        if (root == null || !"1".equals(text(root, "status"))) {
            return null;
        }
        JsonValue routeValue = root.get("route");
        if (routeValue == null || routeValue.getValueType() != JsonValue.ValueType.OBJECT) {
            return null;
        }
        JsonValue pathsValue = routeValue.asJsonObject().get("paths");
        if (pathsValue == null || pathsValue.getValueType() != JsonValue.ValueType.ARRAY
                || pathsValue.asJsonArray().isEmpty()) {
            return null;
        }
        JsonValue pathValue = pathsValue.asJsonArray().get(0);
        if (pathValue.getValueType() != JsonValue.ValueType.OBJECT) {
            return null;
        }
        String duration = scalarText(pathValue.asJsonObject().get("duration"));
        if (duration == null) {
            return null;
        }
        try {
            double seconds = Double.parseDouble(duration);
            return seconds < 0 ? null : (int) Math.ceil(seconds / 60.0);
        } catch (NumberFormatException failure) {
            return null;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String coordinate(double value) {
        return String.format(Locale.ROOT, "%.6f", value);
    }

    private static String text(JsonObject object, String key) {
        if (object == null) {
            return null;
        }
        return scalarText(object.get(key));
    }

    private static String scalarText(JsonValue value) {
        if (value == null) {
            return null;
        }
        if (value.getValueType() == JsonValue.ValueType.STRING) {
            String text = ((JsonString) value).getString();
            return text == null || text.isBlank() ? null : text;
        }
        if (value.getValueType() == JsonValue.ValueType.NUMBER) {
            return value instanceof JsonNumber ? ((JsonNumber) value).toString() : null;
        }
        return null;
    }

    /** Daily map: numbered stops in visit order with the estimate to the next stop. */
    public List<GeographyViews.MapStop> map(TripEntity trip, LocalDate day) {
        LocalDate chosen = day == null ? trip.startDay : day;
        ZoneId zone = ZoneId.of(trip.zone);
        List<OccurrenceEntity> all = itinerary.items(trip.id);
        List<OccurrenceEntity> stops = new ArrayList<>();
        for (OccurrenceEntity item : all) {
            LocalDate localDate = item.startUtc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDate();
            if (localDate.equals(chosen)) {
                stops.add(item);
            }
        }
        List<GeographyViews.MapStop> views = new ArrayList<>();
        for (int i = 0; i < stops.size(); i++) {
            OccurrenceEntity item = stops.get(i);
            ProposalEntity proposal = em.find(ProposalEntity.class, item.proposalId);
            GeographyViews.MapStop view = new GeographyViews.MapStop();
            view.itemId = item.id;
            if (proposal != null) {
                view.location = place(proposal);
            }
            if (i + 1 < stops.size()) {
                OccurrenceEntity next = stops.get(i + 1);
                ProposalEntity nextProposal = em.find(ProposalEntity.class, next.proposalId);
                view.next = estimate(trip.id, item.toCity, item.toPlace, next.fromCity, next.fromPlace);
                if (nextProposal == null) {
                    view.next = null;
                }
            }
            views.add(view);
        }
        return views;
    }

    private GeographyViews.Place place(ProposalEntity proposal) {
        GeographyViews.Place place = new GeographyViews.Place();
        place.name = proposal.name;
        place.address = proposal.location;
        place.placeId = proposal.providerId;
        place.latitude = proposal.latitude == null ? null : proposal.latitude.doubleValue();
        place.longitude = proposal.longitude == null ? null : proposal.longitude.doubleValue();
        place.source = "PROPOSAL";
        return place;
    }

    private ProposalEntity findProposal(long tripId, Long cityId, String place) {
        if (place == null || place.isBlank()) {
            return null;
        }
        List<ProposalEntity> rows = em.createQuery("select p from ProposalEntity p where p.tripId = :trip "
                        + "and p.deleted = false and lower(p.location) = :place order by p.id",
                        ProposalEntity.class)
                .setParameter("trip", tripId)
                .setParameter("place", place.trim().toLowerCase())
                .setMaxResults(20)
                .getResultList();
        for (ProposalEntity row : rows) {
            if (cityId == null || (row.cityId != null && row.cityId.equals(cityId))) {
                return row;
            }
        }
        return rows.isEmpty() ? null : rows.get(0);
    }
}
