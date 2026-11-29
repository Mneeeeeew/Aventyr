package com.example.mapsforgetester.domain.repository

import com.example.mapsforgetester.domain.model.GnssInfo
import kotlinx.coroutines.flow.StateFlow

interface GnssRepository {
    val gnssInfo: StateFlow<GnssInfo>
    fun startMonitoring()
    fun stopMonitoring()
}
