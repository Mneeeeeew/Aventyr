package com.example.mapsforgetester.data.repository

import android.content.Context
import com.example.mapsforgetester.domain.model.MapFileState
import com.example.mapsforgetester.domain.repository.MapRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Implementation of [MapRepository].
 * Responsible for managing offline map file storage in local internal app storage.
 */

//Note: berlin_sample.map was downloaded from
//download.mapsforge.org

class MapRepositoryImpl(
    private val context: Context
) : MapRepository {

    private val mapFileName = "berlin.map"

    override suspend fun getOrExtractMapFile(): MapFileState = withContext(Dispatchers.IO) {
        val targetFile = File(context.filesDir, mapFileName)
        val expectedSize = try {
            context.assets.openFd("berlin_sample.map").use { it.length }
        } catch (_: Exception) {
            0L
        }

        if (targetFile.exists() && targetFile.length() > 0L && (expectedSize == 0L || targetFile.length() == expectedSize)) {
            return@withContext MapFileState.Success(targetFile)
        }

        try {
            context.assets.open("berlin_sample.map").use { inputStream ->
                targetFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream) //berlin_sample.map bytes are copied to targetFile
                }
            }
            if (targetFile.exists() && targetFile.length() > 0L) {
                MapFileState.Success(targetFile)
            } else {
                MapFileState.Error("Extracted map file is empty.")
            }
        } catch (e: Exception) {
            MapFileState.Error("Failed to extract offline map: ${e.localizedMessage}")
        }
    }

    override fun getMapFile(): File? {
        val file = File(context.filesDir, mapFileName)
        return if (file.exists() && file.length() > 0) file else null
    }
}
