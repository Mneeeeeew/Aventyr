package com.example.mapsforgetester.data.graph

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.mapsforgetester.domain.model.GraphEdge
import com.example.mapsforgetester.domain.model.GraphNode
import com.example.mapsforgetester.domain.model.RoadGraph
import java.io.File

/**
 * SQLite helper for opening the GeoPackage file (`berlin.gpkg`) and reading graph vertices and edges.
 */
class GraphDatabaseHelper(private val context: Context) {

    companion object {
        const val GPKG_ASSET_NAME = "berlin.gpkg"
        const val GPKG_DB_NAME = "berlin.gpkg"
    }

    /**
     * Copies the GeoPackage file from assets to the application database path if it does not already exist.
     */
    fun getOrExtractDatabaseFile(): File {
        val targetFile = context.getDatabasePath(GPKG_DB_NAME)
        if (!targetFile.exists() || targetFile.length() == 0L) {
            targetFile.parentFile?.mkdirs()
            context.assets.open(GPKG_ASSET_NAME).use { inputStream ->
                targetFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
        }
        return targetFile
    }

    /**
     * Opens the GeoPackage SQLite database, reads all vertices (nodes) and edges,
     * builds the adjacency list in memory preserving attributes (u, v, key, length, geometry, highway, maxspeed, osmid),
     * closes the database, and returns the constructed [RoadGraph].
     */
    fun loadRoadGraph(): RoadGraph {
        val dbFile = getOrExtractDatabaseFile()
        val db = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )

        val stringPool = HashMap<String, String>()
        fun intern(s: String?): String? {
            if (s == null) return null
            return stringPool.getOrPut(s) { s }
        }

        val nodesMap = HashMap<Long, GraphNode>(1200000)
        db.rawQuery("SELECT osmid, y, x FROM nodes", null).use { cursor ->
            val osmidCol = cursor.getColumnIndexOrThrow("osmid")
            val yCol = cursor.getColumnIndexOrThrow("y")
            val xCol = cursor.getColumnIndexOrThrow("x")

            while (cursor.moveToNext()) {
                val osmid = cursor.getLong(osmidCol)
                val lat = cursor.getDouble(yCol)
                val lon = cursor.getDouble(xCol)
                nodesMap[osmid] = GraphNode(id = osmid, latitude = lat, longitude = lon)
            }
        }

        val adjacencyList = HashMap<Long, MutableList<GraphEdge>>(1200000)
        val queryEdges = "SELECT fid, u, v, \"key\", length, geom, highway, maxspeed, osmid, name, oneway FROM edges"

        db.rawQuery(queryEdges, null).use { cursor ->
            val fidCol = cursor.getColumnIndexOrThrow("fid")
            val uCol = cursor.getColumnIndexOrThrow("u")
            val vCol = cursor.getColumnIndexOrThrow("v")
            val keyCol = cursor.getColumnIndexOrThrow("key")
            val lengthCol = cursor.getColumnIndexOrThrow("length")
            val geomCol = cursor.getColumnIndexOrThrow("geom")
            val highwayCol = cursor.getColumnIndexOrThrow("highway")
            val maxspeedCol = cursor.getColumnIndexOrThrow("maxspeed")
            val osmidCol = cursor.getColumnIndexOrThrow("osmid")
            val nameCol = cursor.getColumnIndexOrThrow("name")
            val onewayCol = cursor.getColumnIndexOrThrow("oneway")

            while (cursor.moveToNext()) {
                val fid = cursor.getLong(fidCol)
                val u = cursor.getLong(uCol)
                val v = cursor.getLong(vCol)
                val key = cursor.getLong(keyCol)
                val length = cursor.getDouble(lengthCol)
                val geom = if (cursor.isNull(geomCol)) null else cursor.getBlob(geomCol)
                val highway = intern(cursor.getString(highwayCol))
                val maxspeed = intern(cursor.getString(maxspeedCol))
                val osmidStr = cursor.getString(osmidCol)
                val name = intern(cursor.getString(nameCol)) ?: ""
                val onewayVal = cursor.getString(onewayCol)
                val isOneWay = onewayVal == "1" || onewayVal?.equals("true", ignoreCase = true) == true

                val forwardEdge = GraphEdge(
                    id = fid,
                    u = u,
                    v = v,
                    key = key,
                    length = length,
                    geometry = geom,
                    highway = highway,
                    maxspeed = maxspeed,
                    osmid = osmidStr,
                    name = name,
                    isOneWay = isOneWay
                )

                adjacencyList.getOrPut(u) { ArrayList(2) }.add(forwardEdge)

                if (!isOneWay) {
                    val reverseEdge = GraphEdge(
                        id = -fid,
                        u = v,
                        v = u,
                        key = key,
                        length = length,
                        geometry = geom,
                        highway = highway,
                        maxspeed = maxspeed,
                        osmid = osmidStr,
                        name = name,
                        isOneWay = false
                    )
                    adjacencyList.getOrPut(v) { ArrayList(2) }.add(reverseEdge)
                }
            }
        }

        db.close()

        return RoadGraph(nodesMap, adjacencyList)
    }
}
