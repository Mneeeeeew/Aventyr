package com.example.mapsforgetester.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.mapsforgetester.domain.model.GalileoSatellite
import com.example.mapsforgetester.domain.model.GnssInfo
import com.example.mapsforgetester.domain.model.LocationData
import com.example.mapsforgetester.domain.repository.GnssRepository
import com.example.mapsforgetester.domain.util.GnssFixMonitor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GnssRepositoryImpl(context: Context) : GnssRepository {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var monitor = GnssFixMonitor()
    private var monitoring = false
    private var satellites = emptyList<GalileoSatellite>()
    private val _gnssInfo = MutableStateFlow(monitor.at(SystemClock.elapsedRealtime()))
    override val gnssInfo: StateFlow<GnssInfo> = _gnssInfo.asStateFlow()

    private val expireFixes = object : Runnable {
        override fun run() {
            if (!monitoring) return
            publish(monitor.at(SystemClock.elapsedRealtime()))
            handler.postDelayed(this, 1000)
        }
    }

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!monitoring) return
            @Suppress("DEPRECATION")
            val mock = if (Build.VERSION.SDK_INT >= 31) location.isMock else location.isFromMockProvider
            val fix = LocationData(
                location.latitude, location.longitude,
                if (location.hasAltitude()) location.altitude else Double.NaN,
                if (location.hasAccuracy()) location.accuracy else Float.NaN,
                location.time, location.elapsedRealtimeNanos, mock
            )
            publish(monitor.submit(fix, SystemClock.elapsedRealtime()))
        }

        override fun onProviderDisabled(provider: String) = resetFixes()

        override fun onProviderEnabled(provider: String) = Unit

        @Deprecated("Called by older Android versions")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            if (!monitoring) return
            satellites = (0 until status.satelliteCount)
                .filter { status.getConstellationType(it) == GnssStatus.CONSTELLATION_GALILEO }
                .map {
                    GalileoSatellite(status.getSvid(it), status.getCn0DbHz(it), status.getElevationDegrees(it),
                        status.getAzimuthDegrees(it), status.usedInFix(it))
                }
            publish(monitor.at(SystemClock.elapsedRealtime()))
        }

        override fun onStopped() {
            if (!monitoring) return
            satellites = emptyList()
            publish(monitor.at(SystemClock.elapsedRealtime()))
        }
    }

    @SuppressLint("MissingPermission")
    override fun startMonitoring() {
        if (monitoring || manager == null) return
        try {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, handler.looper)
            @Suppress("DEPRECATION")
            manager.registerGnssStatusCallback(gnssCallback, handler)
            monitoring = true
            handler.post(expireFixes)
        } catch (_: SecurityException) {
            stopMonitoring()
        } catch (_: IllegalArgumentException) {
            stopMonitoring()
        }
    }

    override fun stopMonitoring() {
        monitoring = false
        handler.removeCallbacks(expireFixes)
        manager?.removeUpdates(listener)
        manager?.unregisterGnssStatusCallback(gnssCallback)
        resetFixes()
    }

    private fun resetFixes() {
        monitor = GnssFixMonitor()
        satellites = emptyList()
        publish(monitor.at(SystemClock.elapsedRealtime()))
    }

    private fun publish(info: GnssInfo) {
        _gnssInfo.value = info.copy(galileoSatellites = satellites)
    }
}
