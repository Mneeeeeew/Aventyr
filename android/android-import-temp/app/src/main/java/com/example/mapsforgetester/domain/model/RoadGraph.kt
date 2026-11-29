package com.example.mapsforgetester.domain.model

/**
 * In-memory representation of the road network graph.
 * Provides adjacency lookup for pathfinding and spatial snapping to the nearest graph node.
 */
class RoadGraph(
    val nodes: Map<Long, GraphNode>,
    val adjacencyList: Map<Long, List<GraphEdge>>
) {

    /**
     * Gets outgoing edges for a given node ID.
     */
    fun getEdgesFrom(nodeId: Long): List<GraphEdge> {
        return adjacencyList[nodeId] ?: emptyList()
    }

    /**
     * Finds the nearest [GraphNode] to a given target coordinate [GeoPoint].
     * Returns null if the graph contains no nodes.
     * Uses fast scaled distance calculation for performance with large road networks.
     */
    fun findNearestNode(point: GeoPoint): GraphNode? {
        if (nodes.isEmpty()) return null

        val targetLat = point.latitude
        val targetLon = point.longitude
        val cosLat = Math.cos(Math.toRadians(targetLat))

        var minDistanceSq = Double.MAX_VALUE
        var nearestNode: GraphNode? = null

        for (node in nodes.values) {
            val dLat = node.latitude - targetLat
            val dLon = (node.longitude - targetLon) * cosLat
            val distSq = dLat * dLat + dLon * dLon

            if (distSq < minDistanceSq) {
                minDistanceSq = distSq
                nearestNode = node
            }
        }

        return nearestNode
    }
}
