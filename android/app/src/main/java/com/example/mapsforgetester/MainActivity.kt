package com.example.mapsforgetester

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mapsforgetester.data.repository.GnssRepositoryImpl
import com.example.mapsforgetester.data.repository.GraphRepositoryImpl
import com.example.mapsforgetester.data.repository.MapRepositoryImpl
import com.example.mapsforgetester.data.repository.MotionSensorRepositoryImpl
import com.example.mapsforgetester.ui.map.MapViewModel
import com.example.mapsforgetester.ui.navigation.MainNavigation
import com.example.mapsforgetester.ui.theme.MapsForgeTesterTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: MapViewModel

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshLocationPermission() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val mapRepository = MapRepositoryImpl(applicationContext)
        val graphRepository = GraphRepositoryImpl(applicationContext)
        val gnssRepository = GnssRepositoryImpl(applicationContext)
        val motionSensorRepository = MotionSensorRepositoryImpl(applicationContext)

        setContent {
            val vm: MapViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                factory = MapViewModel.provideFactory(
                    mapRepository,
                    graphRepository,
                    gnssRepository,
                    motionSensorRepository
                )
            )
            viewModel = vm

            val uiState by vm.uiState.collectAsStateWithLifecycle()

            androidx.compose.runtime.LaunchedEffect(vm) {
                refreshLocationPermission()
            }

            MapsForgeTesterTheme(darkTheme = uiState.isDarkTheme) {
                MainNavigation(viewModel = vm)
            }
        }

        if (!hasFineLocation()) {
            requestPermissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        }
    }

    override fun onStart() {
        super.onStart()
        if (::viewModel.isInitialized) viewModel.updateLocationPermission(hasFineLocation())
    }

    override fun onStop() {
        if (::viewModel.isInitialized) viewModel.pauseLocationMonitoring()
        super.onStop()
    }

    private fun refreshLocationPermission() {
        if (::viewModel.isInitialized && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.updateLocationPermission(hasFineLocation())
        }
    }

    private fun hasFineLocation() = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
}
