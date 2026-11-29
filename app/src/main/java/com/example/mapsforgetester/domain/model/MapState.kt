package com.example.mapsforgetester.domain.model

import com.example.mapsforgetester.domain.routing.RouteResult
import org.mapsforge.core.model.BoundingBox
import java.io.File

/**
 * Represents the state of loading the offline map file (.map).
 */
sealed interface MapFileState {
    object Loading : MapFileState
    data class Success(val mapFile: File) : MapFileState
    data class Error(val message: String) : MapFileState
}

/**
 * Represents the state of loading the road graph from GeoPackage.
 */
sealed interface GraphState {
    object Loading : GraphState
    data class Success(val roadGraph: RoadGraph) : GraphState
    data class Error(val message: String) : GraphState
}

/**
 * State container for the Map UI.
 */
data class MapUiState(
    val mapFileState: MapFileState = MapFileState.Loading,
    val graphState: GraphState = GraphState.Loading,
    val centerPoint: GeoPoint = GeoPoint(52.5200, 13.4050), // Default center (Berlin)
    val mapBoundingBox: BoundingBox? = null,
    val deviceLocation: GeoPoint? = GeoPoint(52.5200, 13.4050), // Static Berlin device location
    val isDeviceLocationOnMap: Boolean = true,
    val startPoint: GeoPoint? = null,
    val destinationPoint: GeoPoint? = null,
    val startNode: GraphNode? = null,
    val destinationNode: GraphNode? = null,
    val roadGraph: RoadGraph? = null,
    val routeResult: RouteResult? = null,
    val isRouting: Boolean = false,
    val routingError: String? = null,
    val zoomLevel: Byte = 16,
    val gnssInfo: GnssInfo = GnssInfo(
        state = GnssState.VALID,
        isInitialDefaultState = false,
        location = LocationData(
            latitude = 52.5200,
            longitude = 13.4050,
            altitude = 34.0,
            accuracy = 2.0f,
            time = 1000L,
            elapsedRealtimeNanos = 2000L
        )
    ),
    val motionData: MotionData = MotionData(),
    val hasLocationPermission: Boolean = true,
    val isDarkTheme: Boolean = false,
    val isSearchOverlayOpen: Boolean = false,
    val selectedDestinationName: String? = null
)
