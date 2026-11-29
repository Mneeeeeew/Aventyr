package com.example.mapsforgetester.domain.model

data class GnssInfo(
    val state: GnssState = GnssState.VALID, // Initial state must be VALID as per specs
    val isInitialDefaultState: Boolean = true,
    val location: LocationData? = null,
    val galileoSatellites: List<GalileoSatellite> = emptyList(),
    val lastFixRealtimeNanos: Long = 0L
)
