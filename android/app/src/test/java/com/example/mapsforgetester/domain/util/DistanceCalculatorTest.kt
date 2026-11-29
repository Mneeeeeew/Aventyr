package com.example.mapsforgetester.domain.util

import com.example.mapsforgetester.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceCalculatorTest {

    @Test
    fun samePoint_returnsZeroDistance() {
        val p = GeoPoint(43.7384, 7.4246)
        val distance = DistanceCalculator.distanceMeters(p, p)
        assertEquals(0.0, distance, 0.001)
    }

    @Test
    fun knownCoordinates_calculatesApproximateDistance() {
        // Distance between Monaco Casino (43.7384, 7.4246) and Port Hercules North (43.7368, 7.4215) is ~300 meters
        val p1 = GeoPoint(43.7384, 7.4246)
        val p2 = GeoPoint(43.7368, 7.4215)

        val distance = DistanceCalculator.distanceMeters(p1, p2)
        assertEquals(300.0, distance, 50.0)
    }
}
