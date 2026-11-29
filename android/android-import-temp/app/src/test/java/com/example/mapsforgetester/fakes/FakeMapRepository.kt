package com.example.mapsforgetester.fakes

import com.example.mapsforgetester.domain.model.MapFileState
import com.example.mapsforgetester.domain.repository.MapRepository
import java.io.File

class FakeMapRepository(
    var resultState: MapFileState = MapFileState.Success(File("fake.map"))
) : MapRepository {

    override suspend fun getOrExtractMapFile(): MapFileState {
        return resultState
    }

    override fun getMapFile(): File? {
        return if (resultState is MapFileState.Success) {
            (resultState as MapFileState.Success).mapFile
        } else {
            null
        }
    }
}
