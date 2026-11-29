package com.example.mapsforgetester.domain.util

import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GnssInfo
import com.example.mapsforgetester.domain.model.GnssRejection
import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.LocationData

/** Evaluates road-navigation fixes using Android's monotonic clock. */
class GnssFixMonitor(private val evaluator: GnssStateEvaluator = GnssStateEvaluator()) {
    private var lastGoodFix: LocationData? = null
    private var current = GnssInfo(state = GnssState.LOST, isInitialDefaultState = false)

    fun submit(fix: LocationData, nowMillis: Long): GnssInfo {
        val previous = lastGoodFix
        val state = evaluator.evaluate(fix, nowMillis)
        val rejection = when {
            fix.isMock -> GnssRejection.MOCK_LOCATION
            fix.latitude !in -90.0..90.0 || fix.longitude !in -180.0..180.0 ||
                !fix.accuracy.isFinite() || fix.accuracy <= 0 || fix.elapsedRealtimeNanos <= 0 ||
                fix.elapsedRealtimeNanos / 1_000_000L > nowMillis -> GnssRejection.INVALID_FIX
            fix.elapsedRealtimeNanos <= current.lastFixRealtimeNanos ->
                GnssRejection.OUT_OF_ORDER
            state == GnssState.VALID && previous != null && movedTooFar(previous, fix) ->
                GnssRejection.IMPLAUSIBLE_MOVEMENT
            else -> null
        }

        if (rejection != null) {
            current = current.copy(state = GnssState.DEGRADED, location = null, rejection = rejection)
        } else if (state != GnssState.LOST) {
            if (state == GnssState.VALID) lastGoodFix = fix
            current = current.copy(
                state = state,
                location = fix,
                lastFixRealtimeNanos = fix.elapsedRealtimeNanos,
                rejection = null
            )
        }
        return at(nowMillis)
    }

    fun at(nowMillis: Long): GnssInfo {
        val lastFixMillis = current.lastFixRealtimeNanos / 1_000_000L
        if (lastFixMillis == 0L || nowMillis - lastFixMillis > evaluator.maxFixAgeMillis) {
            current = current.copy(state = GnssState.LOST, location = null)
        }
        return current
    }

    private fun movedTooFar(previous: LocationData, fix: LocationData): Boolean {
        val seconds = (fix.elapsedRealtimeNanos - previous.elapsedRealtimeNanos) / 1_000_000_000.0
        val distance = DistanceCalculator.distanceMeters(
            GeoPoint(previous.latitude, previous.longitude), GeoPoint(fix.latitude, fix.longitude)
        )
        return distance > 60.0 * seconds + previous.accuracy + fix.accuracy
    }
}
