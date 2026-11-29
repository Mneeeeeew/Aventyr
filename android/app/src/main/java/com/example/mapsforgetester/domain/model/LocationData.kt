package com.example.mapsforgetester.domain.model

data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val accuracy: Float,
    val time: Long,
    val elapsedRealtimeNanos: Long,
    val isMock: Boolean = false
)
