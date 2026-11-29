package com.example.mapsforgetester.data.graph

import com.example.mapsforgetester.domain.model.GraphEdge
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.util.DistanceCalculator

/**
 * Preprocessed sample road network graph for Monaco area.
 */
object MonacoGraphData {

    fun getSampleNodes(): List<GraphNode> {
        return listOf(
            GraphNode(1L, 43.7384, 7.4246), // Casino de Monte-Carlo
            GraphNode(2L, 43.7368, 7.4215), // Port Hercules North
            GraphNode(3L, 43.7345, 7.4208), // Port Hercules South
            GraphNode(4L, 43.7312, 7.4190), // Palais Princier / Monaco-Ville
            GraphNode(5L, 43.7405, 7.4295), // Larvotto Beach / Ave Princesse Grace
            GraphNode(6L, 43.7420, 7.4260), // Beausoleil Border
            GraphNode(7L, 43.7375, 7.4170), // Jardin Exotique
            GraphNode(8L, 43.7395, 7.4210), // Boulevard de Suisse
            GraphNode(9L, 43.7350, 7.4255), // Oceanographic Museum
            GraphNode(10L, 43.7435, 7.4320) // Grimaldi Forum / East Bay
        )
    }

    fun getSampleEdges(nodes: List<GraphNode>): List<GraphEdge> {
        val nodeMap = nodes.associateBy { it.id }

        fun createEdge(id: Long, src: Long, tgt: Long, name: String, oneWay: Boolean = false): List<GraphEdge> {
            val srcNode = nodeMap[src]!!
            val tgtNode = nodeMap[tgt]!!
            val dist = DistanceCalculator.distanceMeters(srcNode.geoPoint, tgtNode.geoPoint)

            val forward = GraphEdge(
                id = id,
                sourceNodeId = src,
                targetNodeId = tgt,
                distanceMeters = dist,
                name = name,
                isOneWay = oneWay
            )

            return if (oneWay) {
                listOf(forward)
            } else {
                val reverse = GraphEdge(
                    id = id + 1000L,
                    sourceNodeId = tgt,
                    targetNodeId = src,
                    distanceMeters = dist,
                    name = name,
                    isOneWay = false
                )
                listOf(forward, reverse)
            }
        }

        val edges = mutableListOf<GraphEdge>()
        edges.addAll(createEdge(1L, 1L, 2L, "Avenue de Monte-Carlo"))
        edges.addAll(createEdge(2L, 2L, 3L, "Boulevard Albert 1er"))
        edges.addAll(createEdge(3L, 3L, 4L, "Avenue de la Porte Neuve"))
        edges.addAll(createEdge(4L, 1L, 5L, "Avenue Princesse Grace"))
        edges.addAll(createEdge(5L, 1L, 8L, "Boulevard de Suisse"))
        edges.addAll(createEdge(6L, 8L, 6L, "Boulevard de France"))
        edges.addAll(createEdge(7L, 2L, 7L, "Boulevard du Jardin Exotique"))
        edges.addAll(createEdge(8L, 3L, 9L, "Avenue Saint-Martin"))
        edges.addAll(createEdge(9L, 5L, 10L, "Avenue Princesse Grace Extension"))
        edges.addAll(createEdge(10L, 6L, 5L, "Avenue de Saint-Roman"))

        return edges
    }
}
