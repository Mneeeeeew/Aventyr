package com.example.mapsforgetester.data.repository

import android.content.Context
import android.os.SystemClock
import com.example.mapsforgetester.domain.model.GnssInfo
import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.LocationData
import com.example.mapsforgetester.domain.repository.GnssRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Implementation of [GnssRepository] using a fixed static location in Berlin center (52.5200, 13.4050).
 * Real device location requests via system LocationManager are removed.
 */
class GnssRepositoryImpl(
    context: Context
) : GnssRepository {

    private val staticBerlinLocation = LocationData(
        latitude = 52.5200,
        longitude = 13.4050,
        altitude = 34.0,
        accuracy = 2.0f,
        time = System.currentTimeMillis(),
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    )

    private val _gnssInfo = MutableStateFlow(
        GnssInfo(
            state = GnssState.VALID,
            isInitialDefaultState = false,
            location = staticBerlinLocation,
            lastFixRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        )
    )
    override val gnssInfo: StateFlow<GnssInfo> = _gnssInfo.asStateFlow()

    override fun startMonitoring() {
        // Active with static Berlin location
    }

    override fun stopMonitoring() {
        // Stopped
    }
}
