package com.example.mapsforgetester.ui.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mapsforgetester.data.graph.MonacoGraphData
import com.example.mapsforgetester.domain.model.GnssInfo
import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.MapFileState
import java.util.Locale

data class GraphSearchOption(
    val displayName: String,
    val category: String,
    val node: GraphNode
)

@Composable
fun MapScreen(
    viewModel: MapViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize()) {
        when (val state = uiState.mapFileState) {
            is MapFileState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Loading offline map file...")
                }
            }
            is MapFileState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Error Loading Map",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = state.message)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadMapFile() }) {
                        Text("Retry")
                    }
                }
            }
            is MapFileState.Success -> {
                // Map container occupying the full screen with nothing covering the map and route
                MapViewContainer(
                    mapFile = state.mapFile,
                    centerPoint = uiState.centerPoint,
                    deviceLocation = uiState.deviceLocation,
                    startPoint = uiState.startPoint,
                    destinationPoint = uiState.destinationPoint,
                    startNode = uiState.startNode,
                    destinationNode = uiState.destinationNode,
                    roadGraph = uiState.roadGraph,
                    routeResult = uiState.routeResult,
                    zoomLevel = uiState.zoomLevel,
                    isDeviceLocationOnMap = uiState.isDeviceLocationOnMap,
                    onMapTap = { viewModel.onMapTap(it) },
                    modifier = Modifier.fillMaxSize()
                )

                // Top Right Corner: GNSS Status Badge (VALID = green, DEGRADED = orange, LOST = red)
                GnssTopRightBadge(
                    gnssInfo = uiState.gnssInfo,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                )

                // Bottom UI: Search Bar or Destination & Build Route Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    if (uiState.destinationPoint != null) {
                        // Destination Card at Bottom
                        SelectedDestinationBottomCard(
                            destinationName = uiState.selectedDestinationName ?: "Selected Destination",
                            destinationPoint = uiState.destinationPoint,
                            isRouting = uiState.isRouting,
                            routeResult = uiState.routeResult,
                            routingError = uiState.routingError,
                            onBuildRoute = { viewModel.buildRouteFromDeviceToDestination() },
                            onClearDestination = { viewModel.clearSelectedPoints() },
                            onOpenSearch = { viewModel.setSearchOverlayOpen(true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    } else {
                        // Bottom Search Bar
                        BottomSearchBar(
                            onTapSearch = { viewModel.setSearchOverlayOpen(true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            }
        }

        // Fullscreen Search Overlay
        AnimatedVisibility(
            visible = uiState.isSearchOverlayOpen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            SearchOptionsOverlay(
                nodes = uiState.roadGraph?.nodes?.values?.toList() ?: MonacoGraphData.getSampleNodes(),
                onSelectOption = { option ->
                    viewModel.selectDestinationNode(option.node, option.displayName)
                },
                onCloseOverlay = { viewModel.setSearchOverlayOpen(false) }
            )
        }
    }
}

@Composable
private fun GnssTopRightBadge(
    gnssInfo: GnssInfo,
    modifier: Modifier = Modifier
) {
    val stateColor = when (gnssInfo.state) {
        GnssState.VALID -> Color(0xFF2E7D32)
        GnssState.DEGRADED -> Color(0xFFF57C00)
        GnssState.LOST -> Color(0xFFC62828)
    }

    Surface(
        color = stateColor,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(Color.White, shape = CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "GNSS: ${gnssInfo.state.name}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun BottomSearchBar(
    onTapSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onTapSearch() },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        shadowElevation = 8.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search Bar",
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Where to? Search graph nodes...",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SelectedDestinationBottomCard(
    destinationName: String,
    destinationPoint: com.example.mapsforgetester.domain.model.GeoPoint?,
    isRouting: Boolean,
    routeResult: com.example.mapsforgetester.domain.routing.RouteResult?,
    routingError: String?,
    onBuildRoute: () -> Unit,
    onClearDestination: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = destinationName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    destinationPoint?.let { pt ->
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = String.format(Locale.US, "Coordinates: %.5f, %.5f", pt.latitude, pt.longitude),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = onClearDestination) {
                    Icon(Icons.Default.Close, contentDescription = "Clear destination")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isRouting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Calculating route from device location...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (routeResult != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Route Calculated",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Distance: %.2f m (%.2f km)",
                                    routeResult.totalDistanceMeters,
                                    routeResult.totalDistanceMeters / 1000.0
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(onClick = onOpenSearch) {
                            Text("New Search")
                        }
                    }
                }
            } else {
                if (routingError != null) {
                    Text(
                        text = routingError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Button(
                    onClick = onBuildRoute,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = "Build Route")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Build Route", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchOptionsOverlay(
    nodes: List<GraphNode>,
    onSelectOption: (GraphSearchOption) -> Unit,
    onCloseOverlay: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val sampleNamedNodes = remember(nodes) {
        nodes.mapIndexed { index, node ->
            val sampleNames = listOf(
                "Substation Alpha", "Water Valve 104", "Gas Regulator Station B",
                "Emergency Hub Central", "District Heating Plant North", "Intersection Main St",
                "Monaco Port Junction", "Casino Avenue Node", "Boulevard Station"
            )
            val name = sampleNames.getOrElse(index % sampleNames.size) { "Graph Node #${node.id}" }
            GraphSearchOption(
                displayName = "$name (#${node.id})",
                category = "Graph Node Network",
                node = node
            )
        }
    }

    val filteredOptions = remember(searchQuery, sampleNamedNodes) {
        if (searchQuery.isBlank()) {
            sampleNamedNodes.take(50)
        } else {
            sampleNamedNodes.filter {
                it.displayName.contains(searchQuery, ignoreCase = true) ||
                        it.category.contains(searchQuery, ignoreCase = true) ||
                        it.node.id.toString().contains(searchQuery) ||
                        it.node.latitude.toString().contains(searchQuery) ||
                        it.node.longitude.toString().contains(searchQuery)
            }.take(50)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Destination", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onCloseOverlay) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to map")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search graph nodes by name, ID, or coords...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Graph Destination Options (${filteredOptions.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredOptions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No graph nodes found matching filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filteredOptions) { option ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectOption(option) },
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "Coords: %.5f, %.5f",
                                            option.node.latitude,
                                            option.node.longitude
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
