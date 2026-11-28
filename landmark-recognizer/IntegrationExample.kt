package ua.aventyr.integration

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import ua.aventyr.landmark.AndroidLandmarkRecognizer
import ua.aventyr.landmark.LandmarkRecognizer

/** Call from an IO coroutine or a single background executor. Reuse the instance across frames. */
class AventyrLandmarks(context: Context, packDir: File) : AutoCloseable {
    private val recognizer = AndroidLandmarkRecognizer.open(context.applicationContext, packDir)

    /** segmentId is null for a global search, or an ID present in catalogue.json. */
    fun recognize(frame: Bitmap, segmentId: String? = null): LandmarkRecognizer.Result =
        recognizer.recognize(frame, segmentId)

    override fun close() = recognizer.close()
}
