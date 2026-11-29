package com.example.mapsforgetester.domain.model

data class GnssInfo(
    val state: GnssState = GnssState.VALID, // Initial state must be VALID as per specs
    val isInitialDefaultState: Boolean = true,
    val location: LocationData? = null,
    val galileoSatellites: List<GalileoSatellite> = emptyList(),
    val lastFixRealtimeNanos: Long = 0L,
    val rejection: GnssRejection? = null
)

enum class GnssRejection(val message: String) {
    MOCK_LOCATION("Android marked this fix as a mock location."),
    INVALID_FIX("GNSS supplied an invalid fix."),
    OUT_OF_ORDER("GNSS supplied an out-of-order fix."),
    IMPLAUSIBLE_MOVEMENT("GNSS reported an implausible position jump.")
}
