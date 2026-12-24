package edu.cst3492.tripsync.geography;

import java.math.BigDecimal;

/**
 * A4 fallback transfer estimate.
 *
 * <p>Used when no route estimate is available. Straight line distance never replaces a real route and
 * the result is always labelled with its source. An unknown relationship produces no number at all.
 */
public final class TransferEstimator {

    public enum Source {
        ROUTE,
        DISTANCE,
        CITY,
        SAME,
        UNKNOWN
    }

    public record Estimate(Integer minutes, Source source, boolean manualCheck) {
    }

    private static final double EARTH_RADIUS_KM = 6371.0;

    private TransferEstimator() {
    }

    public static Estimate estimate(String fromPlace, Long fromCity, BigDecimal fromLat, BigDecimal fromLon,
                                    String toPlace, Long toCity, BigDecimal toLat, BigDecimal toLon) {
        boolean samePlace = fromPlace != null && toPlace != null
                && fromPlace.trim().equalsIgnoreCase(toPlace.trim())
                && fromCity != null && fromCity.equals(toCity);
        if (samePlace) {
            return new Estimate(0, Source.SAME, false);
        }

        if (fromCity != null && toCity != null) {
            if (!fromCity.equals(toCity)) {
                return new Estimate(120, Source.CITY, true);
            }
            if (fromLat == null || fromLon == null || toLat == null || toLon == null) {
                return new Estimate(30, Source.CITY, false);
            }
            double km = haversineKm(fromLat.doubleValue(), fromLon.doubleValue(),
                    toLat.doubleValue(), toLon.doubleValue());
            int minutes;
            if (km <= 1.0) {
                minutes = 15;
            } else if (km <= 5.0) {
                minutes = 30;
            } else if (km <= 15.0) {
                minutes = 60;
            } else {
                minutes = 90;
            }
            return new Estimate(minutes, Source.DISTANCE, false);
        }

        return new Estimate(null, Source.UNKNOWN, true);
    }

    static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(dLon / 2), 2);
        a = Math.min(1.0, Math.max(0.0, a));
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }
}
