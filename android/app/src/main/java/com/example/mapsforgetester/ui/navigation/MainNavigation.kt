package com.example.mapsforgetester.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.mapsforgetester.ui.gnss.GnssScreen
import com.example.mapsforgetester.ui.gnss.EvidenceScreen
import com.example.mapsforgetester.ui.map.MapScreen
import com.example.mapsforgetester.ui.map.MapViewModel
import com.example.mapsforgetester.ui.settings.SettingsScreen

sealed class Screen(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Map : Screen("map", "Map", Icons.Default.Map)
    object Gnss : Screen("gnss", "GNSS", Icons.Default.SatelliteAlt)
    object Evidence : Screen("evidence", "Evidence", Icons.Default.Place)
    object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun MainNavigation(
    viewModel: MapViewModel,
    modifier: Modifier = Modifier
) {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Map) }

    val items = listOf(
        Screen.Map,
        Screen.Gnss,
        Screen.Evidence,
        Screen.Settings
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                items.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        selected = currentScreen == screen,
                        onClick = { currentScreen = screen }
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)

        when (currentScreen) {
            is Screen.Map -> MapScreen(viewModel = viewModel, modifier = contentModifier)
            is Screen.Gnss -> GnssScreen(viewModel = viewModel, modifier = contentModifier)
            is Screen.Evidence -> EvidenceScreen(modifier = contentModifier)
            is Screen.Settings -> SettingsScreen(viewModel = viewModel, modifier = contentModifier)
        }
    }
}
