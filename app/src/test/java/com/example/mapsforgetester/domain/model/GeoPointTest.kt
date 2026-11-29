package com.example.mapsforgetester.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoPointTest {

    @Test
    fun geoPoint_storesCoordinatesCorrectly() {
        val lat = 43.7384
        val lon = 7.4246
        val point = GeoPoint(lat, lon)

        assertEquals(lat, point.latitude, 0.0001)
        assertEquals(lon, point.longitude, 0.0001)
    }
}
