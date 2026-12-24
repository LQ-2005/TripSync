package edu.cst3492.tripsync.geography;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A4 fallback transfer estimates against AC-66 of docs/requirements/acceptance.md. The thresholds
 * use permitted straight line distance only; an unknown relationship never produces a number.
 */
class TransferEstimatorTest {

    private static final long TOKYO = 1L;
    private static final long OSAKA = 2L;
    private static final BigDecimal LAT = new BigDecimal("35.0000000");
    private static final BigDecimal LON = new BigDecimal("135.0000000");

    private static TransferEstimator.Estimate sameCity(double deltaLatitude) {
        BigDecimal toLat = LAT.add(BigDecimal.valueOf(deltaLatitude));
        return TransferEstimator.estimate("Museum", TOKYO, LAT, LON, "Cafe", TOKYO, toLat, LON);
    }

    @Test
    @DisplayName("AC-66 · distinct same city places at 1, 5, 15 and 16 km give 15, 30, 60 and 90 minutes")
    void distanceBands() {
        assertEquals(15, sameCity(0.008).minutes());
        assertEquals(30, sameCity(0.04).minutes());
        assertEquals(60, sameCity(0.1).minutes());
        assertEquals(90, sameCity(0.15).minutes());

        assertEquals(TransferEstimator.Source.DISTANCE, sameCity(0.04).source());
        assertFalse(sameCity(0.04).manualCheck());
    }

    @Test
    @DisplayName("AC-66 · the same place needs no buffer")
    void samePlaceNeedsNoBuffer() {
        TransferEstimator.Estimate estimate = TransferEstimator.estimate(
                "Museum", TOKYO, LAT, LON, " museum ", TOKYO, LAT, LON);

        assertEquals(0, estimate.minutes());
        assertEquals(TransferEstimator.Source.SAME, estimate.source());
        assertFalse(estimate.manualCheck());
    }

    @Test
    @DisplayName("AC-66 · a same city place without coordinates uses 30 minutes")
    void missingCoordinatesUseTheCityDefault() {
        TransferEstimator.Estimate estimate = TransferEstimator.estimate(
                "Museum", TOKYO, null, null, "Cafe", TOKYO, null, null);

        assertEquals(30, estimate.minutes());
        assertEquals(TransferEstimator.Source.CITY, estimate.source());
        assertFalse(estimate.manualCheck());
    }

    @Test
    @DisplayName("AC-66 · another city screens with at least 120 minutes and asks for a manual check")
    void crossCityNeedsManualReview() {
        TransferEstimator.Estimate estimate = TransferEstimator.estimate(
                "Museum", TOKYO, LAT, LON, "Museum", OSAKA, LAT, LON);

        assertEquals(120, estimate.minutes());
        assertEquals(TransferEstimator.Source.CITY, estimate.source());
        assertTrue(estimate.manualCheck());
    }

    @Test
    @DisplayName("AC-66 · an unknown relationship stays unknown and never blocks")
    void unknownRelationshipStaysUnknown() {
        TransferEstimator.Estimate estimate = TransferEstimator.estimate(
                "Museum", null, null, null, "Cafe", null, null, null);

        assertNull(estimate.minutes());
        assertEquals(TransferEstimator.Source.UNKNOWN, estimate.source());
        assertTrue(estimate.manualCheck());
    }
}
