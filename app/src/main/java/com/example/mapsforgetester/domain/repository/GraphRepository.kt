package com.example.mapsforgetester.domain.repository

import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.RoadGraph

/**
 * Repository interface for managing and loading road network graph data.
 */
interface GraphRepository {
    suspend fun getOrBuildGraph(): RoadGraph
    suspend fun findNearestNode(point: GeoPoint): GraphNode?
}
