package com.example.mapsforgetester.ui.gnss

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ua.aventyr.landmark.AndroidLandmarkRecognizer
import ua.aventyr.landmark.LandmarkRecognizer
import java.io.File
import java.io.IOException

@Composable
fun EvidenceScreen(modifier: Modifier = Modifier, viewModel: EvidenceViewModel = viewModel()) {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        cameraUri?.let { uri ->
            if (saved) viewModel.recognize(uri, captured = true)
            else context.contentResolver.delete(uri, null, null)
        }
        cameraUri = null
    }
    val chooseImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.recognize(it) }
    }
    val chooseReport = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.importReport(it) }
    }

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Text("Berlin landmarks", style = MaterialTheme.typography.headlineSmall)
        Text("Identify a visible landmark for manual orientation during GNSS loss.")
        Button(enabled = !viewModel.recognizing, onClick = {
            try {
                val directory = File(context.cacheDir, "landmark-photos").apply { mkdirs() }
                val file = File.createTempFile("capture-", ".jpg", directory)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.landmark-photos", file)
                cameraUri = uri
                camera.launch(uri)
            } catch (_: ActivityNotFoundException) {
                cameraUri?.let { context.contentResolver.delete(it, null, null) }
                cameraUri = null
                viewModel.landmarkResult = "Camera app unavailable. Choose a photo to continue."
            } catch (_: IOException) {
                viewModel.landmarkResult = "The camera photo could not be saved."
            }
        }) { Text("Take photo") }
        OutlinedButton(enabled = !viewModel.recognizing, onClick = { chooseImage.launch("image/*") }) {
            Text("Choose photo")
        }
        viewModel.landmarkResult?.let { Text(it) }

        Text("Route assessment", style = MaterialTheme.typography.headlineSmall)
        OutlinedButton(onClick = { chooseReport.launch("application/json") }) { Text("Open Aventyr report") }
        viewModel.routeReport?.let { Text(it) }
    }
}

class EvidenceViewModel(application: Application) : AndroidViewModel(application) {
    var landmarkResult by mutableStateOf<String?>(null)
    var routeReport by mutableStateOf<String?>(null)
        private set
    var recognizing by mutableStateOf(false)
        private set

    fun recognize(uri: Uri, captured: Boolean = false) {
        if (recognizing) return
        recognizing = true
        landmarkResult = "Checking photo on this device…"
        val context = getApplication<Application>()
        viewModelScope.launch {
            try {
                landmarkResult = withContext(Dispatchers.IO) {
                    try {
                        AndroidLandmarkRecognizer.open(context, extractPack(context)).use { engine ->
                            val bitmap = decodePhoto(context.contentResolver, uri)
                            try {
                                describe(engine.recognize(bitmap))
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    } finally {
                        if (captured) context.contentResolver.delete(uri, null, null)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("Aventyr", "Landmark recognition failed", error)
                landmarkResult = "Landmark recognition failed. Check storage and try another photo."
            } catch (error: UnsatisfiedLinkError) {
                android.util.Log.w("Aventyr", "Landmark runtime failed", error)
                landmarkResult = "The on-device landmark runtime could not start."
            } finally {
                recognizing = false
            }
        }
    }

    fun importReport(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            routeReport = withContext(Dispatchers.IO) {
                try {
                    val json = resolver.openInputStream(uri)?.use { input ->
                        val bytes = ByteArray(2 * 1024 * 1024 + 1)
                        var size = 0
                        while (size < bytes.size) {
                            val count = input.read(bytes, size, bytes.size - size)
                            if (count <= 0) break
                            size += count
                        }
                        require(size < bytes.size)
                        JSONObject(String(bytes, 0, size, Charsets.UTF_8))
                    } ?: throw IOException("Empty file")
                    json.getString("conclusion").also { require(it.isNotBlank()) }
                } catch (_: Exception) {
                    "This file does not contain a readable Aventyr route conclusion."
                }
            }
        }
    }

    private fun describe(result: LandmarkRecognizer.Result) = when (result.status) {
        LandmarkRecognizer.Status.MATCH -> when (result.landmarkId) {
            "BRANDENBURG_GATE" -> "Possible landmark: Brandenburg Gate"
            "VICTORY_COLUMN" -> "Possible landmark: Victory Column"
            "MARIENKIRCHE" -> "Possible landmark: St. Mary's Church"
            else -> result.landmarkId?.let { "Possible landmark: $it" } ?: "No confirmed landmark."
        }
        LandmarkRecognizer.Status.QWEN_UNAVAILABLE -> "The verification model is unavailable."
        else -> "No confirmed landmark. Try a clear photo of the entire landmark."
    }

    private fun extractPack(context: Context): File {
        val target = File(context.filesDir, "berlin-landmark-pack-v1")
        if (target.isDirectory) return target

        val staging = kotlin.io.path.createTempDirectory(context.filesDir.toPath(), "landmark-pack-").toFile()
        try {
            copyAssets(context, "landmark-pack", staging)
            if (!staging.renameTo(target) && !target.isDirectory) throw IOException("Could not install models")
            return target
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun copyAssets(context: Context, path: String, destination: File) {
        val entries = context.assets.list(path).orEmpty()
        if (entries.isEmpty()) {
            context.assets.open(path).use { source -> destination.outputStream().use(source::copyTo) }
        } else {
            destination.mkdirs()
            entries.forEach { copyAssets(context, "$path/$it", File(destination, it)) }
        }
    }

    private fun decodePhoto(resolver: ContentResolver, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val largest = maxOf(info.size.width, info.size.height)
                decoder.setTargetSampleSize(maxOf(1, (largest + 767) / 768))
            }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = maxOf(1, (maxOf(options.outWidth, options.outHeight) + 767) / 768)
        options.inJustDecodeBounds = false
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Invalid photo")
        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        } catch (_: IOException) {
            null
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }
}
