package com.example.mapsforgetester.domain.routing

import com.example.mapsforgetester.domain.model.GraphEdge
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.RoadGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DijkstraRoutingAlgorithmTest {

    private val algorithm = DijkstraRoutingAlgorithm()

    @Test
    fun sameStartAndTarget_returnsSingleNodeZeroDistance() {
        val node1 = GraphNode(1L, 43.0, 7.0)
        val graph = RoadGraph(mapOf(1L to node1), emptyMap())

        val result = algorithm.findPath(graph, 1L, 1L)
        assertNotNull(result)
        assertEquals(1, result!!.pathNodes.size)
        assertEquals(0.0, result.totalDistanceMeters, 0.001)
    }

    @Test
    fun linearPath_computesCorrectShortestPath() {
        // A (1) -> B (2) -> C (3)
        val n1 = GraphNode(1L, 43.0, 7.0)
        val n2 = GraphNode(2L, 43.1, 7.1)
        val n3 = GraphNode(3L, 43.2, 7.2)

        val e1 = GraphEdge(10L, 1L, 2L, 100.0, "Segment 1")
        val e2 = GraphEdge(20L, 2L, 3L, 150.0, "Segment 2")

        val graph = RoadGraph(
            nodes = mapOf(1L to n1, 2L to n2, 3L to n3),
            adjacencyList = mapOf(
                1L to listOf(e1),
                2L to listOf(e2)
            )
        )

        val result = algorithm.findPath(graph, 1L, 3L)
        assertNotNull(result)
        assertEquals(3, result!!.pathNodes.size)
        assertEquals(listOf(1L, 2L, 3L), result.pathNodes.map { it.id })
        assertEquals(250.0, result.totalDistanceMeters, 0.001)
    }

    @Test
    fun multiplePaths_selectsShortestWeightPath() {
        // Path 1: 1 -> 2 -> 4 (dist = 100 + 100 = 200)
        // Path 2: 1 -> 3 -> 4 (dist = 50 + 50 = 100) -> Shortest!
        val n1 = GraphNode(1L, 43.0, 7.0)
        val n2 = GraphNode(2L, 43.1, 7.1)
        val n3 = GraphNode(3L, 43.2, 7.2)
        val n4 = GraphNode(4L, 43.3, 7.3)

        val graph = RoadGraph(
            nodes = mapOf(1L to n1, 2L to n2, 3L to n3, 4L to n4),
            adjacencyList = mapOf(
                1L to listOf(
                    GraphEdge(10L, 1L, 2L, 100.0, "Long North"),
                    GraphEdge(20L, 1L, 3L, 50.0, "Short South")
                ),
                2L to listOf(GraphEdge(30L, 2L, 4L, 100.0, "North End")),
                3L to listOf(GraphEdge(40L, 3L, 4L, 50.0, "South End"))
            )
        )

        val result = algorithm.findPath(graph, 1L, 4L)
        assertNotNull(result)
        assertEquals(listOf(1L, 3L, 4L), result!!.pathNodes.map { it.id })
        assertEquals(100.0, result.totalDistanceMeters, 0.001)
    }

    @Test
    fun unreachableTarget_returnsNull() {
        val n1 = GraphNode(1L, 43.0, 7.0)
        val n2 = GraphNode(2L, 43.1, 7.1)

        val graph = RoadGraph(
            nodes = mapOf(1L to n1, 2L to n2),
            adjacencyList = emptyMap()
        )

        val result = algorithm.findPath(graph, 1L, 2L)
        assertNull(result)
    }
}
