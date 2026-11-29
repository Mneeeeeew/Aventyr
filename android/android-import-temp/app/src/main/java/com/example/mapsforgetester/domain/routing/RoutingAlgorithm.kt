package com.example.mapsforgetester.domain.routing

import com.example.mapsforgetester.domain.model.RoadGraph

/**
 * Abstraction for shortest-path routing algorithms.
 * Decoupled from Android UI and database components.
 */
interface RoutingAlgorithm {
    fun findPath(graph: RoadGraph, startNodeId: Long, targetNodeId: Long): RouteResult?
}
