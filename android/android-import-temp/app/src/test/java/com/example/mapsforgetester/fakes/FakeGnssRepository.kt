package com.example.mapsforgetester.fakes

import com.example.mapsforgetester.domain.model.GnssInfo
import com.example.mapsforgetester.domain.repository.GnssRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeGnssRepository(
    initialInfo: GnssInfo = GnssInfo()
) : GnssRepository {
    private val _gnssInfo = MutableStateFlow(initialInfo)
    override val gnssInfo: StateFlow<GnssInfo> = _gnssInfo.asStateFlow()

    var startMonitoringCalled = false
    var stopMonitoringCalled = false

    override fun startMonitoring() {
        startMonitoringCalled = true
    }

    override fun stopMonitoring() {
        stopMonitoringCalled = true
    }

    fun emit(info: GnssInfo) {
        _gnssInfo.value = info
    }
}
