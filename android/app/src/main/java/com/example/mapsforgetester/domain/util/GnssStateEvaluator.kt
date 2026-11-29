package com.example.mapsforgetester.domain.util

import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.LocationData

class GnssStateEvaluator(
    val accuracyThresholdMeters: Float = 10.0f,
    val maxFixAgeMillis: Long = 10_000L
) {
    fun evaluate(
        location: LocationData?,
        currentTimeMillis: Long
    ): GnssState {
        if (location == null) {
            return GnssState.LOST
        }

        val fixTimeMillis = location.elapsedRealtimeNanos / 1_000_000L
        val ageMillis = currentTimeMillis - fixTimeMillis

        val effectiveAgeMillis = if (location.elapsedRealtimeNanos == 0L) {
            System.currentTimeMillis() - location.time
        } else {
            ageMillis
        }

        if (effectiveAgeMillis !in 0..maxFixAgeMillis) {
            return GnssState.LOST
        }

        return if (location.accuracy <= accuracyThresholdMeters) {
            GnssState.VALID
        } else {
            GnssState.DEGRADED
        }
    }
}
