package com.example.mapsforgetester.domain.repository

import com.example.mapsforgetester.domain.model.MapFileState
import java.io.File

/**
 * Repository interface for map data management.
 * Abstracts the retrieval and extraction of offline OpenStreetMap data files.
 */
interface MapRepository {
    suspend fun getOrExtractMapFile(): MapFileState
    fun getMapFile(): File?
}
