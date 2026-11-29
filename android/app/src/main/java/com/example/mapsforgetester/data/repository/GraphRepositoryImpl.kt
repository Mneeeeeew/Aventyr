package com.example.mapsforgetester.data.repository

import android.content.Context
import com.example.mapsforgetester.data.graph.GraphDatabaseHelper
import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.RoadGraph
import com.example.mapsforgetester.domain.repository.GraphRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Repository implementation for managing GeoPackage road graph storage and routing.
 */
class GraphRepositoryImpl(
    context: Context
) : GraphRepository {

    private val dbHelper = GraphDatabaseHelper(context.applicationContext)
    private val mutex = Mutex()
    private var cachedGraph: RoadGraph? = null

    override suspend fun getOrBuildGraph(): RoadGraph = withContext(Dispatchers.IO) {
        mutex.withLock {
            cachedGraph?.let { return@withContext it }

            val roadGraph = dbHelper.loadRoadGraph()
            cachedGraph = roadGraph
            roadGraph
        }
    }

    override suspend fun findNearestNode(point: GeoPoint): GraphNode? {
        val graph = getOrBuildGraph()
        return graph.findNearestNode(point)
    }
}
