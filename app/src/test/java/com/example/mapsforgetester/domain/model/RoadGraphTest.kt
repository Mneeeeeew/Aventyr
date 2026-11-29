package com.example.mapsforgetester.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RoadGraphTest {

    @Test
    fun emptyGraph_findNearestNodeReturnsNull() {
        val emptyGraph = RoadGraph(emptyMap(), emptyMap())
        assertNull(emptyGraph.findNearestNode(GeoPoint(43.7384, 7.4246)))
    }

    @Test
    fun graphWithNodes_snapsToClosestNode() {
        val node1 = GraphNode(1L, 43.7384, 7.4246)
        val node2 = GraphNode(2L, 43.7500, 7.4500)

        val graph = RoadGraph(
            nodes = mapOf(1L to node1, 2L to node2),
            adjacencyList = emptyMap()
        )

        // Point near node1
        val targetPoint = GeoPoint(43.7385, 7.4247)
        val nearest = graph.findNearestNode(targetPoint)

        assertNotNull(nearest)
        assertEquals(1L, nearest!!.id)
    }

    @Test
    fun getEdgesFrom_returnsCorrectEdgesForNode() {
        val edge1 = GraphEdge(1L, 1L, 2L, 100.0, "Main St")
        val edge2 = GraphEdge(2L, 1L, 3L, 200.0, "Side St")

        val graph = RoadGraph(
            nodes = mapOf(
                1L to GraphNode(1L, 43.0, 7.0),
                2L to GraphNode(2L, 43.1, 7.1),
                3L to GraphNode(3L, 43.2, 7.2)
            ),
            adjacencyList = mapOf(1L to listOf(edge1, edge2))
        )

        val edges = graph.getEdgesFrom(1L)
        assertEquals(2, edges.size)
        assertEquals("Main St", edges[0].name)
    }
}
