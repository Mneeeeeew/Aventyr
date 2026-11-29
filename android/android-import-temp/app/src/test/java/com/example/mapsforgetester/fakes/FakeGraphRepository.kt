package com.example.mapsforgetester.fakes

import com.example.mapsforgetester.domain.model.GeoPoint
import com.example.mapsforgetester.domain.model.GraphEdge
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.RoadGraph
import com.example.mapsforgetester.domain.repository.GraphRepository

class FakeGraphRepository : GraphRepository {

    private val sampleNodes = mapOf(
        1L to GraphNode(1L, 43.7384, 7.4246),
        2L to GraphNode(2L, 43.7368, 7.4215)
    )

    private val sampleEdges = mapOf(
        1L to listOf(GraphEdge(1L, 1L, 2L, 300.0, "Avenue de Monte-Carlo")),
        2L to listOf(GraphEdge(2L, 2L, 1L, 300.0, "Avenue de Monte-Carlo"))
    )

    private val fakeGraph = RoadGraph(sampleNodes, sampleEdges)

    override suspend fun getOrBuildGraph(): RoadGraph {
        return fakeGraph
    }

    override suspend fun findNearestNode(point: GeoPoint): GraphNode? {
        return fakeGraph.findNearestNode(point)
    }
}
