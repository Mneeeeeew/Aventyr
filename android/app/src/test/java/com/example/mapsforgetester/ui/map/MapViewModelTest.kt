package com.example.mapsforgetester.ui.map

import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GnssInfo
import com.example.mapsforgetester.domain.model.GnssRejection
import com.example.mapsforgetester.domain.model.GnssState
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.LocationData
import com.example.mapsforgetester.domain.model.MapFileState
import com.example.mapsforgetester.domain.model.Vector3D
import com.example.mapsforgetester.fakes.FakeGnssRepository
import com.example.mapsforgetester.fakes.FakeGraphRepository
import com.example.mapsforgetester.fakes.FakeMapRepository
import com.example.mapsforgetester.fakes.FakeMotionSensorRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeMapRepository: FakeMapRepository
    private lateinit var fakeGraphRepository: FakeGraphRepository
    private lateinit var fakeGnssRepository: FakeGnssRepository
    private lateinit var fakeMotionRepository: FakeMotionSensorRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeMapRepository = FakeMapRepository()
        fakeGraphRepository = FakeGraphRepository()
        fakeGnssRepository = FakeGnssRepository()
        fakeMotionRepository = FakeMotionSensorRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): MapViewModel {
        return MapViewModel(
            mapRepository = fakeMapRepository,
            graphRepository = fakeGraphRepository,
            gnssRepository = fakeGnssRepository,
            motionSensorRepository = fakeMotionRepository,
            defaultDispatcher = testDispatcher
        )
    }

    @Test
    fun initialLoading_loadsMapFileAndRoadGraphSuccessfully() = runTest {
        val expectedFile = File("fake.map")
        fakeMapRepository.resultState = MapFileState.Success(expectedFile)

        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(MapFileState.Success(expectedFile), state.mapFileState)
        assertNotNull(state.roadGraph)
        assertEquals(2, state.roadGraph?.nodes?.size)
    }

    @Test
    fun onMapTap_firstTapSetsStartPointAndSnapsToNearestNode() = runTest {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val p1 = GeoPoint(43.7384, 7.4246)
        viewModel.onMapTap(p1)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(p1, state.startPoint)
        assertEquals(1L, state.startNode?.id)
        assertNull(state.destinationPoint)
        assertNull(state.destinationNode)
    }

    @Test
    fun selectDestinationNode_setsDestinationAndClosesSearchOverlay() = runTest {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.setSearchOverlayOpen(true)
        assertTrue(viewModel.uiState.value.isSearchOverlayOpen)

        val targetNode = GraphNode(2L, 43.7368, 7.4215)
        viewModel.selectDestinationNode(targetNode, "Port Hercules North")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSearchOverlayOpen)
        assertEquals(targetNode.geoPoint, state.destinationPoint)
        assertEquals(targetNode, state.destinationNode)
        assertEquals("Port Hercules North", state.selectedDestinationName)
    }

    @Test
    fun buildRouteFromDeviceToDestination_usesDeviceLocationAsPointOfDeparture() = runTest {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val devLoc = LocationData(43.7384, 7.4246, 10.0, 2.0f, 1000L, 2000L)
        fakeGnssRepository.emit(GnssInfo(state = GnssState.VALID, location = devLoc))
        testDispatcher.scheduler.advanceUntilIdle()

        val targetNode = GraphNode(2L, 43.7368, 7.4215)
        viewModel.selectDestinationNode(targetNode, "Target Node")
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.buildRouteFromDeviceToDestination()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(GeoPoint(43.7384, 7.4246), state.startPoint)
        assertEquals(1L, state.startNode?.id)
        assertNotNull(state.routeResult)

        fakeGnssRepository.emit(GnssInfo(state = GnssState.LOST))
        testDispatcher.scheduler.advanceUntilIdle()
        val lostState = viewModel.uiState.value
        assertNull(lostState.startPoint)
        assertNull(lostState.routeResult)
        assertEquals(targetNode, lostState.destinationNode)
    }

    @Test
    fun rejectedFixNeverBecomesTheRouteDeparture() = runTest {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()
        val mock = LocationData(43.7384, 7.4246, 10.0, 2.0f, 1000L, 2000L, isMock = true)
        fakeGnssRepository.emit(GnssInfo(state = GnssState.DEGRADED, location = mock,
            rejection = GnssRejection.MOCK_LOCATION))
        viewModel.selectDestinationNode(GraphNode(2L, 43.7368, 7.4215))
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.buildRouteFromDeviceToDestination()
        testDispatcher.scheduler.advanceUntilIdle()
        assertNull(viewModel.uiState.value.deviceLocation)
        assertNull(viewModel.uiState.value.routeResult)
        assertEquals("Departure location unavailable.", viewModel.uiState.value.routingError)
    }

    @Test
    fun setDarkTheme_updatesState() = runTest {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isDarkTheme)
        viewModel.setDarkTheme(true)
        assertTrue(viewModel.uiState.value.isDarkTheme)
    }

    @Test
    fun clearSelectedPoints_resetsStartAndDestinationPointsAndNodes() = runTest {
        val viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onMapTap(GeoPoint(43.7384, 7.4246))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.clearSelectedPoints()

        val state = viewModel.uiState.value
        assertNull(state.startPoint)
        assertNull(state.startNode)
        assertNull(state.destinationPoint)
        assertNull(state.destinationNode)
        assertNull(state.selectedDestinationName)
    }
}
