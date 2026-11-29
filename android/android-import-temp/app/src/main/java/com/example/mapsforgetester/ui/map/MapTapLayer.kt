package com.example.mapsforgetester.ui.map

import org.mapsforge.core.graphics.Canvas
import org.mapsforge.core.model.BoundingBox
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rotation
import org.mapsforge.map.layer.Layer

/**
 * A transparent Mapsforge Layer that intercepts user tap gestures on the map
 * and converts them into geographic coordinates ([LatLong]).
 */
class MapTapLayer(
    private val onTapCallback: (LatLong) -> Boolean
) : Layer() {

    override fun draw(
        boundingBox: BoundingBox?,
        zoomLevel: Byte,
        canvas: Canvas?,
        point: Point?,
        rotation: Rotation?
    ) {
        // No visual elements to render for gesture capture layer
    }

    override fun onTap(tapLatLong: LatLong?, layerXY: Point?, tapXY: Point?): Boolean {
        if (tapLatLong != null) {
            return onTapCallback(tapLatLong)
        }
        return false
    }
}
