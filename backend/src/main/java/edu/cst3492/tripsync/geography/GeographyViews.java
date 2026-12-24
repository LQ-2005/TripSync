package edu.cst3492.tripsync.geography;

import java.util.List;

/** Response shapes of the map and place endpoints (openapi.json Place, Estimate, MapStop). */
public final class GeographyViews {

    private GeographyViews() {
    }

    public static class Place {
        public String name;
        public String address;
        public String placeId;
        public Double latitude;
        public Double longitude;
        public List<String> hours;
        public String source;
        public String image;
    }

    public static class Estimate {
        public Integer minutes;
        public String source;
        public boolean manualCheck;
    }

    public static class MapStop {
        public Long itemId;
        public Place location;
        public Estimate next;
    }
}
