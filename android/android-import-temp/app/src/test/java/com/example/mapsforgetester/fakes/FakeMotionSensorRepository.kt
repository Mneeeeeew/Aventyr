package com.example.mapsforgetester.fakes

import com.example.mapsforgetester.domain.model.MotionData
import com.example.mapsforgetester.domain.repository.MotionSensorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeMotionSensorRepository(
    initialData: MotionData = MotionData()
) : MotionSensorRepository {
    private val _motionData = MutableStateFlow(initialData)
    override val motionData: StateFlow<MotionData> = _motionData.asStateFlow()

    var startMonitoringCalled = false
    var stopMonitoringCalled = false

    override fun startMonitoring() {
        startMonitoringCalled = true
    }

    override fun stopMonitoring() {
        stopMonitoringCalled = true
    }

    fun emit(data: MotionData) {
        _motionData.value = data
    }
}
