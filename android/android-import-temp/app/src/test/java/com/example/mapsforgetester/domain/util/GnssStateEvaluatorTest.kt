package com.example.mapsforgetester.domain.util

import com.example.mapsforgetester.domain.model.GalileoSatellite
import com.example.mapsforgetester.domain.model.GnssInfo
import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.LocationData
import org.junit.Assert.assertEquals
import org.junit.Test

class GnssStateEvaluatorTest {

    private val evaluator = GnssStateEvaluator(accuracyThresholdMeters = 10.0f, maxFixAgeMillis = 10_000L)

    @Test
    fun initialGnssInfo_isDefaultValid() {
        val info = GnssInfo()
        assertEquals(GnssState.VALID, info.state)
        assertEquals(true, info.isInitialDefaultState)
        assertEquals(emptyList<GalileoSatellite>(), info.galileoSatellites)
    }

    @Test
    fun freshFixWithGoodAccuracy_resultsInValid() {
        val now = 100_000L
        val location = LocationData(
            latitude = 43.0,
            longitude = 7.0,
            altitude = 10.0,
            accuracy = 5.0f, // <= 10m
            time = now - 1000,
            elapsedRealtimeNanos = (now - 1000) * 1_000_000L
        )

        val state = evaluator.evaluate(location, now)
        assertEquals(GnssState.VALID, state)
    }

    @Test
    fun freshFixWithPoorAccuracy_resultsInDegraded() {
        val now = 100_000L
        val location = LocationData(
            latitude = 43.0,
            longitude = 7.0,
            altitude = 10.0,
            accuracy = 20.0f, // > 10m
            time = now - 1000,
            elapsedRealtimeNanos = (now - 1000) * 1_000_000L
        )

        val state = evaluator.evaluate(location, now)
        assertEquals(GnssState.DEGRADED, state)
    }

    @Test
    fun fixOlderThan10Seconds_resultsInLost() {
        val now = 100_000L
        val location = LocationData(
            latitude = 43.0,
            longitude = 7.0,
            altitude = 10.0,
            accuracy = 5.0f,
            time = now - 11_000,
            elapsedRealtimeNanos = (now - 11_000) * 1_000_000L // 11 seconds old (> 10s)
        )

        val state = evaluator.evaluate(location, now)
        assertEquals(GnssState.LOST, state)
    }

    @Test
    fun freshFixAfterLost_restoresAppropriateState() {
        val now = 200_000L
        val oldLocation = LocationData(
            latitude = 43.0,
            longitude = 7.0,
            altitude = 10.0,
            accuracy = 5.0f,
            time = now - 15_000,
            elapsedRealtimeNanos = (now - 15_000) * 1_000_000L
        )
        assertEquals(GnssState.LOST, evaluator.evaluate(oldLocation, now))

        val freshLocation = LocationData(
            latitude = 43.0,
            longitude = 7.0,
            altitude = 10.0,
            accuracy = 8.0f,
            time = now - 500,
            elapsedRealtimeNanos = (now - 500) * 1_000_000L
        )
        assertEquals(GnssState.VALID, evaluator.evaluate(freshLocation, now))
    }

    @Test
    fun noGalileoSatellites_doesNotAutomaticallyResultInLost() {
        val now = 100_000L
        val location = LocationData(
            latitude = 43.0,
            longitude = 7.0,
            altitude = 10.0,
            accuracy = 5.0f,
            time = now - 1000,
            elapsedRealtimeNanos = (now - 1000) * 1_000_000L
        )
        val gnssInfo = GnssInfo(
            state = evaluator.evaluate(location, now),
            isInitialDefaultState = false,
            location = location,
            galileoSatellites = emptyList()
        )

        assertEquals(GnssState.VALID, gnssInfo.state)
    }

    @Test
    fun boundaryConditions_accuracyAndTimeout() {
        val now = 100_000L
        val boundaryAccuracyValid = LocationData(43.0, 7.0, 10.0, 10.0f, now, now * 1_000_000L)
        assertEquals(GnssState.VALID, evaluator.evaluate(boundaryAccuracyValid, now))

        val boundaryAccuracyDegraded = LocationData(43.0, 7.0, 10.0, 10.1f, now, now * 1_000_000L)
        assertEquals(GnssState.DEGRADED, evaluator.evaluate(boundaryAccuracyDegraded, now))

        val boundaryTimeValid = LocationData(43.0, 7.0, 10.0, 5.0f, now - 10_000, (now - 10_000) * 1_000_000L)
        assertEquals(GnssState.VALID, evaluator.evaluate(boundaryTimeValid, now))

        val boundaryTimeLost = LocationData(43.0, 7.0, 10.0, 5.0f, now - 10_001, (now - 10_001) * 1_000_000L)
        assertEquals(GnssState.LOST, evaluator.evaluate(boundaryTimeLost, now))
    }
}
