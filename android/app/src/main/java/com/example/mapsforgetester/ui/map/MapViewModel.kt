package com.example.mapsforgetester.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.GraphState
import com.example.mapsforgetester.domain.model.MapFileState
import com.example.mapsforgetester.domain.model.MapUiState
import com.example.mapsforgetester.domain.repository.GraphRepository
import com.example.mapsforgetester.domain.repository.GnssRepository
import com.example.mapsforgetester.domain.repository.MapRepository
import com.example.mapsforgetester.domain.repository.MotionSensorRepository
import com.example.mapsforgetester.domain.routing.DijkstraRoutingAlgorithm
import com.example.mapsforgetester.domain.routing.RoutingAlgorithm
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel managing UI state for the map screen, routing algorithm execution, GNSS, and motion sensors.
 */
class MapViewModel(
    private val mapRepository: MapRepository,
    private val graphRepository: GraphRepository,
    private val gnssRepository: GnssRepository,
    private val motionSensorRepository: MotionSensorRepository,
    private val routingAlgorithm: RoutingAlgorithm = DijkstraRoutingAlgorithm(),
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var hasCenteredOnLaunch = false
    private var routeGeneration = 0

    init {
        loadMapFile()
        loadRoadGraph()
        startSensorMonitoring()
        observeGnssAndSensors()
    }

    private fun startSensorMonitoring() {
        motionSensorRepository.startMonitoring()
    }

    fun updateLocationPermission(hasPermission: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = hasPermission) }
        if (hasPermission) {
            gnssRepository.startMonitoring()
        } else {
            gnssRepository.stopMonitoring()
        }
    }

    fun pauseLocationMonitoring() = gnssRepository.stopMonitoring()

    private fun observeGnssAndSensors() {
        viewModelScope.launch {
            launch {
                gnssRepository.gnssInfo.collect { info ->
                    _uiState.update { current ->
                        val fix = info.location?.takeIf { info.state == GnssState.VALID && info.rejection == null }?.let {
                            GeoPoint(it.latitude, it.longitude)
                        }
                        val onMap = fix != null && current.mapBoundingBox?.contains(fix.latitude, fix.longitude) != false
                        val clearDeviceRoute = current.usesDeviceDeparture && !onMap
                        if (clearDeviceRoute) routeGeneration++

                        current.copy(
                            gnssInfo = info,
                            deviceLocation = fix,
                            isDeviceLocationOnMap = onMap,
                            startPoint = if (clearDeviceRoute) null else current.startPoint,
                            startNode = if (clearDeviceRoute) null else current.startNode,
                            usesDeviceDeparture = current.usesDeviceDeparture && !clearDeviceRoute,
                            routeResult = if (clearDeviceRoute) null else current.routeResult,
                            isRouting = current.isRouting && !clearDeviceRoute,
                            routingError = if (clearDeviceRoute) "GNSS fix unavailable. Select a departure point." else current.routingError,
                            centerPoint = if (!hasCenteredOnLaunch && onMap) {
                                hasCenteredOnLaunch = true
                                fix
                            } else current.centerPoint
                        )
                    }
                }
            }
            launch {
                motionSensorRepository.motionData.collect { motion ->
                    _uiState.update { it.copy(motionData = motion) }
                }
            }
        }
    }

    fun loadMapFile() {
        viewModelScope.launch {
            _uiState.update { it.copy(mapFileState = MapFileState.Loading) }
            val state = mapRepository.getOrExtractMapFile()
            var bbox: org.mapsforge.core.model.BoundingBox? = null
            var mapCenter = GeoPoint(52.5200, 13.4050) // Berlin

            if (state is MapFileState.Success) {
                try {
                    val mapFileObj = org.mapsforge.map.reader.MapFile(state.mapFile)
                    bbox = mapFileObj.boundingBox()
                    mapFileObj.close()
                    if (bbox != null) {
                        mapCenter = GeoPoint(
                            (bbox.minLatitude + bbox.maxLatitude) / 2.0,
                            (bbox.minLongitude + bbox.maxLongitude) / 2.0
                        )
                    }
                } catch (_: Throwable) {
                    // Ignore map header reading errors (e.g. in unit tests with fake map files)
                }
            }

            _uiState.update { current ->
                current.copy(
                    mapFileState = state,
                    mapBoundingBox = bbox,
                    centerPoint = mapCenter,
                    isDeviceLocationOnMap = current.deviceLocation?.let {
                        bbox?.contains(it.latitude, it.longitude) != false
                    } == true
                )
            }
        }
    }

    private fun loadRoadGraph() {
        viewModelScope.launch {
            _uiState.update { it.copy(graphState = GraphState.Loading) }
            try {
                val graph = graphRepository.getOrBuildGraph()
                _uiState.update { 
                    it.copy(
                        roadGraph = graph,
                        graphState = GraphState.Success(graph)
                    ) 
                }
            } catch (e: Throwable) {
                val errorMessage = e.localizedMessage ?: e.javaClass.simpleName ?: "Unknown graph loading error"
                android.util.Log.e("MapViewModel", "Failed to load road graph", e)
                _uiState.update { 
                    it.copy(
                        roadGraph = null,
                        graphState = GraphState.Error(errorMessage)
                    ) 
                }
            }
        }
    }

    /**
     * Handles user tapping on the map to select points.
     * Snaps selected geographic point to nearest node on the road graph.
     * Automatically triggers Dijkstra shortest-path computation when 2 points are selected.
     */
    fun onMapTap(point: GeoPoint) {
        viewModelScope.launch {
            val nearestNode = graphRepository.findNearestNode(point)

            val currentState = _uiState.value
            when {
                currentState.startPoint == null -> {
                    routeGeneration++
                    _uiState.update {
                        it.copy(
                            startPoint = point,
                            startNode = nearestNode,
                            usesDeviceDeparture = false,
                            isRouting = false,
                            routeResult = null,
                            routingError = null
                        )
                    }
                }
                currentState.destinationPoint == null -> {
                    _uiState.update {
                        it.copy(
                            destinationPoint = point,
                            destinationNode = nearestNode
                        )
                    }
                    val start = _uiState.value.startNode
                    val target = nearestNode
                    if (start != null && target != null) {
                        calculateRoute(start, target)
                    }
                }
                else -> {
                    // Reset and set new start point
                    routeGeneration++
                    _uiState.update {
                        it.copy(
                            startPoint = point,
                            startNode = nearestNode,
                            usesDeviceDeparture = false,
                            isRouting = false,
                            destinationPoint = null,
                            destinationNode = null,
                            routeResult = null,
                            routingError = null
                        )
                    }
                }
            }
        }
    }

    private fun calculateRoute(start: GraphNode, target: GraphNode) {
        val graph = _uiState.value.roadGraph ?: return
        val generation = ++routeGeneration
        _uiState.update { it.copy(isRouting = true, routingError = null) }
        viewModelScope.launch {
            val result = withContext(defaultDispatcher) { routingAlgorithm.findPath(graph, start.id, target.id) }
            if (generation != routeGeneration) return@launch
            _uiState.update { current ->
                if (result != null) {
                    current.copy(
                        routeResult = result,
                        isRouting = false,
                        routingError = null
                    )
                } else {
                    current.copy(
                        routeResult = null,
                        isRouting = false,
                        routingError = "No route found between selected nodes."
                    )
                }
            }
        }
    }

    fun setSearchOverlayOpen(open: Boolean) {
        _uiState.update { it.copy(isSearchOverlayOpen = open) }
    }

    fun setDarkTheme(enabled: Boolean) {
        _uiState.update { it.copy(isDarkTheme = enabled) }
    }

    fun selectDestinationNode(node: GraphNode, displayName: String? = null) {
        viewModelScope.launch {
            routeGeneration++
            _uiState.update { current ->
                current.copy(
                    destinationPoint = node.geoPoint,
                    destinationNode = node,
                    selectedDestinationName = displayName ?: "Node #${node.id}",
                    isSearchOverlayOpen = false,
                    isRouting = false,
                    routeResult = null,
                    routingError = null
                )
            }
        }
    }

    fun buildRouteFromDeviceToDestination() {
        viewModelScope.launch {
            val generation = routeGeneration
            val currentState = _uiState.value
            val destNode = currentState.destinationNode ?: currentState.destinationPoint?.let {
                graphRepository.findNearestNode(it)
            }
            if (destNode == null) {
                _uiState.update { it.copy(routingError = "Destination point not selected.") }
                return@launch
            }

            // Departure is device location by default; fallback to existing startPoint/startNode
            val deviceDeparture = currentState.deviceLocation?.takeIf { currentState.isDeviceLocationOnMap }
            val departureLocation = deviceDeparture ?: currentState.startPoint.takeUnless { currentState.usesDeviceDeparture }
            val startNode = if (departureLocation != null) {
                graphRepository.findNearestNode(departureLocation)
            } else {
                currentState.startNode.takeUnless { currentState.usesDeviceDeparture }
            }

            if (startNode == null) {
                _uiState.update { it.copy(routingError = "Departure location unavailable.") }
                return@launch
            }

            if (generation != routeGeneration) return@launch
            if (deviceDeparture != null &&
                (_uiState.value.deviceLocation == null || !_uiState.value.isDeviceLocationOnMap)) {
                _uiState.update { it.copy(routingError = "GNSS fix unavailable. Select a departure point.") }
                return@launch
            }

            _uiState.update { current ->
                current.copy(
                    startPoint = departureLocation,
                    startNode = startNode,
                    usesDeviceDeparture = deviceDeparture != null,
                    destinationNode = destNode
                )
            }

            calculateRoute(startNode, destNode)
        }
    }

    fun clearSelectedPoints() {
        routeGeneration++
        _uiState.update {
            it.copy(
                startPoint = null,
                startNode = null,
                usesDeviceDeparture = false,
                destinationPoint = null,
                destinationNode = null,
                selectedDestinationName = null,
                routeResult = null,
                isRouting = false,
                routingError = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        gnssRepository.stopMonitoring()
        motionSensorRepository.stopMonitoring()
    }

    companion object {
        fun provideFactory(
            mapRepository: MapRepository,
            graphRepository: GraphRepository,
            gnssRepository: GnssRepository,
            motionSensorRepository: MotionSensorRepository,
            routingAlgorithm: RoutingAlgorithm = DijkstraRoutingAlgorithm()
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MapViewModel(mapRepository, graphRepository, gnssRepository, motionSensorRepository, routingAlgorithm) as T
            }
        }
    }
}
