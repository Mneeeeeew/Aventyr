package com.example.mapsforgetester.domain.repository

import com.example.mapsforgetester.domain.model.MotionData
import kotlinx.coroutines.flow.StateFlow

interface MotionSensorRepository {
    val motionData: StateFlow<MotionData>
    fun startMonitoring()
    fun stopMonitoring()
}
