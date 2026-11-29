package com.example.mapsforgetester.domain.model

data class Vector3D(
    val x: Float,
    val y: Float,
    val z: Float,
    val timestamp: Long
)

data class MotionData(
    val gyroscope: Vector3D? = null,
    val accelerometer: Vector3D? = null
)
