package com.example.mapsforgetester.domain.model

/**
 * Domain representation of a geographic coordinate (latitude and longitude).
 * Kept independent of any UI or Android framework classes.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)
