package com.example.mapsforgetester

import android.app.Application
import org.mapsforge.map.android.graphics.AndroidGraphicFactory

class MapsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize Mapsforge graphic factory before any Mapsforge elements are created
        AndroidGraphicFactory.createInstance(this)
    }
}
