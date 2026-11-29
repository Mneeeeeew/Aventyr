package com.example.mapsforgetester.domain.util

import com.example.mapsforgetester.domain.model.GnssRejection
import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.LocationData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GnssFixMonitorTest {
    private val monitor = GnssFixMonitor()

    private fun fix(at: Long, lon: Double = 13.405, accuracy: Float = 5f, mock: Boolean = false) =
        LocationData(52.52, lon, 30.0, accuracy, at, at * 1_000_000L, mock)

    @Test fun startsWithoutInventingALocation() {
        assertEquals(GnssState.LOST, monitor.at(100_000).state)
        assertNull(monitor.at(100_000).location)
    }

    @Test fun rejectsAndroidMockFixAndAcceptsRealFix() {
        val mock = monitor.submit(fix(100_000, mock = true), 100_000)
        assertEquals(GnssRejection.MOCK_LOCATION, mock.rejection)
        assertNull(mock.location)
        assertEquals(GnssState.VALID, monitor.submit(fix(101_000), 101_000).state)
    }

    @Test fun rejectsRepeatedJumpAndRecoversNearLastGoodFix() {
        monitor.submit(fix(100_000), 100_000)
        for (at in 101_000L..104_000L step 1000) {
            val jumped = monitor.submit(fix(at, lon = 13.5), at)
            assertEquals(GnssRejection.IMPLAUSIBLE_MOVEMENT, jumped.rejection)
            assertNull(jumped.location)
        }
        val recovery = fix(105_000, lon = 13.4052)
        assertEquals(recovery, monitor.submit(recovery, 105_000).location)
        assertNull(monitor.at(105_000).rejection)
    }

    @Test fun acceptsOrdinaryRoadMovementAndUncertainty() {
        monitor.submit(fix(100_000), 100_000)
        val moved = fix(101_000, lon = 13.4055)
        assertEquals(moved, monitor.submit(moved, 101_000).location)
        assertEquals(GnssState.DEGRADED, monitor.submit(fix(102_000, accuracy = 40f), 102_000).state)
        assertEquals(GnssState.VALID, monitor.submit(fix(103_000, lon = 13.406), 103_000).state)
    }

    @Test fun poorAccuracyDoesNotMoveTheContinuityAnchor() {
        monitor.submit(fix(100_000), 100_000)
        monitor.submit(fix(101_000, lon = 13.5, accuracy = 70f), 101_000)
        assertEquals(GnssRejection.IMPLAUSIBLE_MOVEMENT,
            monitor.submit(fix(102_000, lon = 13.5), 102_000).rejection)
    }

    @Test fun expiresLastFixAndRecoversAfterSignalLoss() {
        monitor.submit(fix(100_000), 100_000)
        assertEquals(GnssState.VALID, monitor.at(110_000).state)
        assertEquals(GnssState.LOST, monitor.at(110_001).state)
        assertNull(monitor.at(110_001).location)
        assertEquals(GnssState.VALID, monitor.submit(fix(111_000, lon = 13.406), 111_000).state)
    }

    @Test fun rejectsStaleFutureAndReplayedTimestamps() {
        assertEquals(GnssState.LOST, monitor.submit(fix(80_000), 100_000).state)
        assertEquals(GnssRejection.INVALID_FIX, monitor.submit(fix(110_000), 100_000).rejection)
        monitor.submit(fix(100_000), 100_000)
        val replay = monitor.submit(fix(100_000), 101_000)
        assertEquals(GnssRejection.OUT_OF_ORDER, replay.rejection)
        assertNull(replay.location)
    }

    @Test fun rejectsInvalidCoordinatesAndMissingAccuracy() {
        assertEquals(GnssRejection.INVALID_FIX, monitor.submit(fix(100_000, lon = Double.NaN), 100_000).rejection)
        assertEquals(GnssRejection.INVALID_FIX, monitor.submit(fix(100_000, accuracy = Float.NaN), 100_000).rejection)
        assertEquals(GnssRejection.INVALID_FIX, monitor.submit(fix(100_000, lon = 181.0), 100_000).rejection)
    }
}
