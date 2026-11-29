package ua.aventyr.landmark;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import ai.onnxruntime.OrtException;
import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.UUID;

/** Synchronous Kotlin-compatible Android API. Open and call it on a worker thread. */
public final class AndroidLandmarkRecognizer implements Closeable {
    private final LandmarkRecognizer engine;

    private AndroidLandmarkRecognizer(LandmarkRecognizer engine) {
        this.engine = engine;
    }

    public static AndroidLandmarkRecognizer open(Context context, File pack) throws IOException, OrtException, JSONException {
        return open(context, pack, LandmarkRecognizer.DEFAULT_MIN_SIMILARITY,
                LandmarkRecognizer.DEFAULT_MIN_MARGIN);
    }

    public static AndroidLandmarkRecognizer open(Context context, File pack, float minSimilarity, float minMargin)
            throws IOException, OrtException, JSONException {
        File libraries = new File(context.getApplicationInfo().nativeLibraryDir);
        File executable = new File(libraries, "libaventyr_qwen_server.so");
        if (!executable.canExecute()) {
            throw new IOException("ARM64 Qwen executable missing. Enable jniLibs.useLegacyPackaging in the app.");
        }
        File logs = new File(context.getCacheDir(), "aventyr-landmark-" + UUID.randomUUID());
        return new AndroidLandmarkRecognizer(new LandmarkRecognizer(pack, executable, logs, new BitmapCodec(),
                minSimilarity, minMargin));
    }

    public LandmarkRecognizer.Result recognize(Bitmap bitmap) throws OrtException {
        return recognize(bitmap, null);
    }

    public LandmarkRecognizer.Result recognize(Bitmap bitmap, String segmentId) throws OrtException {
        return engine.recognize(fromBitmap(bitmap), segmentId);
    }

    private static LandmarkRecognizer.Frame fromBitmap(Bitmap bitmap) {
        Bitmap software = bitmap;
        if (bitmap.getConfig() != null && "HARDWARE".equals(bitmap.getConfig().name())) {
            software = bitmap.copy(Bitmap.Config.ARGB_8888, false);
            if (software == null) throw new IllegalArgumentException("Unable to read hardware Bitmap");
        }
        int width = software.getWidth();
        int height = software.getHeight();
        double scale = Math.min(1.0, 768.0 / Math.max(width, height));
        Bitmap scaled = software;
        try {
            if (scale < 1.0) {
                scaled = Bitmap.createScaledBitmap(software, Math.max(1, (int) Math.round(width * scale)),
                        Math.max(1, (int) Math.round(height * scale)), true);
            }
            int w = scaled.getWidth();
            int h = scaled.getHeight();
            int[] pixels = new int[w * h];
            scaled.getPixels(pixels, 0, w, 0, 0, w, h);
            return new LandmarkRecognizer.Frame(w, h, pixels);
        } finally {
            if (scaled != software) scaled.recycle();
            if (software != bitmap) software.recycle();
        }
    }

    @Override
    public void close() throws IOException {
        engine.close();
    }

    private static final class BitmapCodec implements LandmarkRecognizer.ImageCodec {
        @Override
        public LandmarkRecognizer.Frame read(File file) throws IOException {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            if (options.outWidth < 1 || options.outHeight < 1) throw new IOException("Invalid image " + file);
            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 1536) {
                options.inSampleSize *= 2;
            }
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
            if (bitmap == null) throw new IOException("Invalid image " + file);
            try {
                return fromBitmap(bitmap);
            } finally {
                bitmap.recycle();
            }
        }

        @Override
        public byte[] jpeg(LandmarkRecognizer.Frame frame) throws IOException {
            Bitmap bitmap = Bitmap.createBitmap(frame.pixels, frame.width, frame.height, Bitmap.Config.ARGB_8888);
            try {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) throw new IOException("JPEG encoding failed");
                return output.toByteArray();
            } finally {
                bitmap.recycle();
            }
        }
    }
}
