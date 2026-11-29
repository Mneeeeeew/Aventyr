package com.example.mapsforgetester.domain.routing

import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GraphNode

/**
 * Data class containing the shortest route result computed by a routing algorithm.
 */
data class RouteResult(
    val pathNodes: List<GraphNode>,
    val waypoints: List<GeoPoint>,
    val totalDistanceMeters: Double,
    val executionTimeMs: Long
)
