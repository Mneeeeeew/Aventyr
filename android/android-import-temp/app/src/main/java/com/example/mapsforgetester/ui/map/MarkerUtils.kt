package com.example.mapsforgetester.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import org.mapsforge.core.graphics.Bitmap as MapsforgeBitmap
import org.mapsforge.map.android.graphics.AndroidGraphicFactory

object MarkerUtils {

    /**
     * Creates a circular bitmap marker converted to Mapsforge Bitmap format.
     */
    fun createCircleMarker(
        fillColor: Int,
        strokeColor: Int = Color.WHITE,
        radiusPx: Float = 24f
    ): MapsforgeBitmap {
        val size = (radiusPx * 2 + 8).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = size / 2f

        val fillPaint = Paint().apply {
            color = fillColor
            isAntiAlias = true
            style = Paint.Style.FILL
        }
        canvas.drawCircle(center, center, radiusPx, fillPaint)

        val strokePaint = Paint().apply {
            color = strokeColor
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawCircle(center, center, radiusPx, strokePaint)

        val drawable = BitmapDrawable(null, bitmap)
        return AndroidGraphicFactory.convertToBitmap(drawable)
    }
}
