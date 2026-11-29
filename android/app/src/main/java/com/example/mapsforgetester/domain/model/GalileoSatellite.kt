package com.example.mapsforgetester.domain.model

data class GalileoSatellite(
    val svid: Int,
    val cN0DbHz: Float,
    val elevationDegrees: Float,
    val azimuthDegrees: Float,
    val usedInFix: Boolean
)
