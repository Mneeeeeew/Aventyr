package com.example.mapsforgetester.domain.routing

import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GraphEdge
import com.example.mapsforgetester.domain.model.RoadGraph
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.PriorityQueue

/**
 * Implementation of Dijkstra's Shortest Path Algorithm for finding the optimal route
 * between two nodes in a [RoadGraph].
 *
 * Time Complexity: O((V + E) log V) using a PriorityQueue (Min-Heap).
 * Kept strictly independent of Android framework APIs.
 */
class DijkstraRoutingAlgorithm : RoutingAlgorithm {

    private data class NodeDistancePair(
        val nodeId: Long,
        val distance: Double
    ) : Comparable<NodeDistancePair> {
        override fun compareTo(other: NodeDistancePair): Int {
            return this.distance.compareTo(other.distance)
        }
    }

    override fun findPath(graph: RoadGraph, startNodeId: Long, targetNodeId: Long): RouteResult? {
        val startTime = System.currentTimeMillis()

        if (!graph.nodes.containsKey(startNodeId) || !graph.nodes.containsKey(targetNodeId)) {
            return null
        }

        if (startNodeId == targetNodeId) {
            val singleNode = graph.nodes[startNodeId] ?: return null
            return RouteResult(
                pathNodes = listOf(singleNode),
                waypoints = listOf(singleNode.geoPoint),
                totalDistanceMeters = 0.0,
                executionTimeMs = System.currentTimeMillis() - startTime
            )
        }

        val distances = HashMap<Long, Double>()
        val previousNodes = HashMap<Long, Long>()
        val previousEdges = HashMap<Long, GraphEdge>()
        val visited = HashSet<Long>()
        val priorityQueue = PriorityQueue<NodeDistancePair>()

        distances[startNodeId] = 0.0
        priorityQueue.add(NodeDistancePair(startNodeId, 0.0))

        while (priorityQueue.isNotEmpty()) {
            val currentPair = priorityQueue.poll() ?: break
            val currentNodeId = currentPair.nodeId

            if (currentNodeId == targetNodeId) {
                break
            }

            if (!visited.add(currentNodeId)) {
                continue
            }

            val currentDistance = currentPair.distance
            val outgoingEdges = graph.getEdgesFrom(currentNodeId)

            for (edge in outgoingEdges) {
                val neighborId = edge.targetNodeId
                if (visited.contains(neighborId)) continue

                val newDistance = currentDistance + edge.distanceMeters
                val oldDistance = distances[neighborId] ?: Double.POSITIVE_INFINITY

                if (newDistance < oldDistance) {
                    distances[neighborId] = newDistance
                    previousNodes[neighborId] = currentNodeId
                    previousEdges[neighborId] = edge
                    priorityQueue.add(NodeDistancePair(neighborId, newDistance))
                }
            }
        }

        val totalDistance = distances[targetNodeId] ?: return null
        if (totalDistance == Double.POSITIVE_INFINITY) {
            return null // Target node unreachable
        }

        // Reconstruct shortest path from target back to start
        val pathNodeIds = mutableListOf<Long>()
        val pathEdges = mutableListOf<GraphEdge>()

        var curr: Long? = targetNodeId
        while (curr != null) {
            pathNodeIds.add(curr)
            val edge = previousEdges[curr]
            if (edge != null) {
                pathEdges.add(edge)
            }
            curr = previousNodes[curr]
        }
        pathNodeIds.reverse()
        pathEdges.reverse()

        val pathNodes = pathNodeIds.mapNotNull { graph.nodes[it] }

        // Build detailed waypoints along edge geometries when available
        val waypoints = mutableListOf<GeoPoint>()
        var currentNodeId = startNodeId

        for (edge in pathEdges) {
            val isReversed = edge.u != currentNodeId
            val geomWaypoints = parseGeoPackageGeometry(edge.geometry, isReversed)

            if (geomWaypoints.isNotEmpty()) {
                if (waypoints.isNotEmpty() && waypoints.last() == geomWaypoints.first()) {
                    waypoints.addAll(geomWaypoints.subList(1, geomWaypoints.size))
                } else {
                    waypoints.addAll(geomWaypoints)
                }
            } else {
                val node = graph.nodes[currentNodeId]
                if (node != null && (waypoints.isEmpty() || waypoints.last() != node.geoPoint)) {
                    waypoints.add(node.geoPoint)
                }
            }
            currentNodeId = if (isReversed) edge.u else edge.v
        }

        val targetNode = graph.nodes[targetNodeId]
        if (targetNode != null && (waypoints.isEmpty() || waypoints.last() != targetNode.geoPoint)) {
            waypoints.add(targetNode.geoPoint)
        }

        if (waypoints.isEmpty()) {
            waypoints.addAll(pathNodes.map { it.geoPoint })
        }

        val elapsedTime = System.currentTimeMillis() - startTime

        return RouteResult(
            pathNodes = pathNodes,
            waypoints = waypoints,
            totalDistanceMeters = totalDistance,
            executionTimeMs = elapsedTime
        )
    }

    private fun parseGeoPackageGeometry(geometry: ByteArray?, isReversed: Boolean): List<GeoPoint> {
        if (geometry == null || geometry.size < 8) return emptyList()

        try {
            // Check GeoPackage magic header "GP" (0x47, 0x50)
            if (geometry[0] != 0x47.toByte() || geometry[1] != 0x50.toByte()) return emptyList()

            val flags = geometry[3].toInt()
            val envelopeType = (flags shr 1) and 0x07
            val envelopeSize = when (envelopeType) {
                0 -> 0
                1 -> 32
                2, 3 -> 48
                4 -> 64
                else -> 0
            }

            val wkbOffset = 8 + envelopeSize
            if (geometry.size < wkbOffset + 9) return emptyList()

            val isLittleEndian = geometry[wkbOffset].toInt() == 1
            val buffer = ByteBuffer.wrap(geometry, wkbOffset + 1, geometry.size - wkbOffset - 1).apply {
                order(if (isLittleEndian) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN)
            }

            val geomType = buffer.int
            if (geomType % 1000 != 2) return emptyList()

            val numPoints = buffer.int
            if (numPoints <= 0 || numPoints > 10000) return emptyList()

            val points = ArrayList<GeoPoint>(numPoints)
            repeat(numPoints) {
                val lon = buffer.double
                val lat = buffer.double
                points.add(GeoPoint(lat, lon))
            }

            return if (isReversed) points.reversed() else points
        } catch (_: Exception) {
            return emptyList()
        }
    }
}
