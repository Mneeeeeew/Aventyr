package com.example.mapsforgetester.domain.model

/**
 * Represents a node (vertex/intersection) in the road network graph.
 */
data class GraphNode(
    val id: Long,
    val latitude: Double,
    val longitude: Double
) {
    val geoPoint: GeoPoint
        get() = GeoPoint(latitude, longitude)
}
