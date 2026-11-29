package ua.aventyr.landmark;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** DINOv2 retrieves one landmark. Qwen verifies its best reference image. */
public final class LandmarkRecognizer implements Closeable {
    public static final float DEFAULT_MIN_SIMILARITY = 0.55f;
    public static final float DEFAULT_MIN_MARGIN = 0.05f;
    private static final int INPUT_SIZE = 224;
    private static final float[] MEAN = {0.485f, 0.456f, 0.406f};
    private static final float[] STD = {0.229f, 0.224f, 0.225f};

    interface ImageCodec {
        Frame read(File file) throws IOException;
        byte[] jpeg(Frame frame) throws IOException;
    }

    static final class Frame {
        final int width;
        final int height;
        final int[] pixels;

        Frame(int width, int height, int[] pixels) {
            if (width < 1 || height < 1 || (long) width * height != pixels.length) {
                throw new IllegalArgumentException("Invalid image dimensions");
            }
            this.width = width;
            this.height = height;
            this.pixels = pixels;
        }

        Frame resize(int newWidth, int newHeight) {
            if (width == newWidth && height == newHeight) return this;
            int[] resized = new int[newWidth * newHeight];
            for (int y = 0; y < newHeight; y++) {
                double sy = Math.max(0, Math.min(height - 1, (y + 0.5) * height / newHeight - 0.5));
                int top = (int) sy;
                int bottom = Math.min(top + 1, height - 1);
                for (int x = 0; x < newWidth; x++) {
                    double sx = Math.max(0, Math.min(width - 1, (x + 0.5) * width / newWidth - 0.5));
                    int left = (int) sx;
                    int right = Math.min(left + 1, width - 1);
                    int a = pixels[top * width + left];
                    int b = pixels[top * width + right];
                    int c = pixels[bottom * width + left];
                    int d = pixels[bottom * width + right];
                    int color = 0xff000000;
                    for (int shift = 0; shift <= 16; shift += 8) {
                        double upper = blend((a >> shift) & 255, (b >> shift) & 255, sx - left);
                        double lower = blend((c >> shift) & 255, (d >> shift) & 255, sx - left);
                        color |= ((int) Math.round(blend(upper, lower, sy - top))) << shift;
                    }
                    resized[y * newWidth + x] = color;
                }
            }
            return new Frame(newWidth, newHeight, resized);
        }

        Frame fit(int maxWidth, int maxHeight) {
            double scale = Math.min(1.0, Math.min((double) maxWidth / width, (double) maxHeight / height));
            return resize(Math.max(1, (int) Math.round(width * scale)),
                          Math.max(1, (int) Math.round(height * scale)));
        }

        private static double blend(double a, double b, double fraction) {
            return a + (b - a) * fraction;
        }
    }

    public enum Status {
        MATCH, NO_CANDIDATE, LOW_SIMILARITY, AMBIGUOUS, QWEN_REJECTED, QWEN_UNAVAILABLE
    }

    public static final class Result {
        public final Status status;
        public final String landmarkId;
        public final String candidateId;
        public final Float similarity;
        public final Float margin;
        public final long elapsedMs;

        private Result(Status status, Landmark candidate, Float similarity, Float margin, long started) {
            this.status = status;
            this.candidateId = candidate == null ? null : candidate.id;
            this.landmarkId = status == Status.MATCH ? candidateId : null;
            this.similarity = similarity;
            this.margin = margin;
            this.elapsedMs = (System.nanoTime() - started) / 1_000_000;
        }
    }

    private static final class Reference {
        final Frame image;
        final float[] embedding;

        Reference(Frame image, float[] embedding) {
            this.image = image;
            this.embedding = embedding;
        }
    }

    private static final class Landmark {
        final String id;
        final Set<String> segments;
        final List<Reference> references;
        final float minSimilarity;

        Landmark(String id, Set<String> segments, List<Reference> references, float minSimilarity) {
            this.id = id;
            this.segments = segments;
            this.references = references;
            this.minSimilarity = minSimilarity;
        }
    }

    private final OrtEnvironment environment = OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final ImageCodec codec;
    private final LocalQwen qwen;
    private final List<Landmark> landmarks;
    private final float minSimilarity;
    private final float minMargin;
    private boolean closed;

    LandmarkRecognizer(File pack, File executable, File cache, ImageCodec codec,
                       float minSimilarity, float minMargin) throws IOException, OrtException, JSONException {
        if (!(minSimilarity >= 0f && minSimilarity <= 1f && minMargin >= 0f && minMargin <= 2f)) {
            throw new IllegalArgumentException("Invalid similarity or margin threshold");
        }
        this.codec = codec;
        this.minSimilarity = minSimilarity;
        this.minMargin = minMargin;
        this.qwen = new LocalQwen(executable, cache, new File(pack, "models"));
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(2);
            options.setInterOpNumThreads(1);
            session = environment.createSession(new File(pack, "models/dinov2-small.onnx").getPath(), options);
        }
        try {
            this.landmarks = loadCatalogue(pack);
        } catch (Exception failure) {
            try {
                session.close();
            } catch (OrtException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private List<Landmark> loadCatalogue(File pack) throws IOException, OrtException, JSONException {
        File catalogue = new File(pack, "catalogue.json");
        JSONObject content = new JSONObject(new String(Files.readAllBytes(catalogue.toPath()), StandardCharsets.UTF_8));
        if (content.getInt("version") != 1) throw new IOException("Unsupported catalogue version");
        JSONArray rows = content.getJSONArray("landmarks");
        if (rows.length() == 0) throw new IOException("Empty landmark catalogue");
        Set<String> ids = new HashSet<>();
        List<Landmark> result = new ArrayList<>();
        File root = new File(pack, "references").getCanonicalFile();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String id = row.getString("id");
            if (id.trim().isEmpty() || !ids.add(id)) throw new IOException("Invalid or duplicate landmark ID: " + id);
            double floor = row.has("min_similarity") ? row.getDouble("min_similarity") : 0.0;
            if (!(floor >= 0.0 && floor <= 1.0)) throw new IOException("Invalid similarity threshold for " + id);
            Set<String> segments = new HashSet<>();
            JSONArray entries = row.optJSONArray("segments");
            if (entries != null) {
                for (int j = 0; j < entries.length(); j++) segments.add(entries.getString(j));
            }
            JSONArray files = row.getJSONArray("photos");
            if (files.length() == 0) throw new IOException("No references for " + id);
            List<Reference> refs = new ArrayList<>();
            for (int j = 0; j < files.length(); j++) {
                File image = new File(root, files.getString(j)).getCanonicalFile();
                if (!image.toPath().startsWith(root.toPath()) || !image.isFile()) {
                    throw new IOException("Invalid reference for " + id + ": " + files.getString(j));
                }
                Frame frame = codec.read(image).fit(768, 768);
                refs.add(new Reference(frame.fit(206, 220), features(frame)));
            }
            result.add(new Landmark(id, segments, refs, (float) floor));
        }
        return result;
    }

    synchronized Result recognize(Frame frame, String segmentId) throws OrtException {
        if (closed) throw new IllegalStateException("Recognizer is closed");
        long started = System.nanoTime();
        float[] embedding = null;
        Landmark bestLandmark = null;
        Reference bestRef = null;
        float score = Float.NEGATIVE_INFINITY;
        float secondScore = Float.NEGATIVE_INFINITY;
        for (Landmark landmark : landmarks) {
            if (segmentId != null && !landmark.segments.contains(segmentId)) continue;
            if (embedding == null) embedding = features(frame);
            Reference nearest = null;
            float similarity = Float.NEGATIVE_INFINITY;
            for (Reference ref : landmark.references) {
                float value = dot(ref.embedding, embedding);
                if (value > similarity) {
                    similarity = value;
                    nearest = ref;
                }
            }
            if (similarity > score) {
                secondScore = score;
                score = similarity;
                bestLandmark = landmark;
                bestRef = nearest;
            } else {
                secondScore = Math.max(secondScore, similarity);
            }
        }
        if (bestLandmark == null) return new Result(Status.NO_CANDIDATE, null, null, null, started);
        Float margin = Float.isFinite(secondScore) ? score - secondScore : null;
        if (score < Math.max(minSimilarity, bestLandmark.minSimilarity)) {
            return new Result(Status.LOW_SIMILARITY, bestLandmark, score, margin, started);
        }
        if (margin != null && margin < minMargin) return new Result(Status.AMBIGUOUS, bestLandmark, score, margin, started);
        Status status;
        try {
            Frame pair = comparison(bestRef.image, frame.fit(206, 220));
            status = qwen.matches(codec.jpeg(pair)) ? Status.MATCH : Status.QWEN_REJECTED;
        } catch (IOException | JSONException failure) {
            status = Status.QWEN_UNAVAILABLE;
        }
        return new Result(status, bestLandmark, score, margin, started);
    }

    private float[] features(Frame frame) throws OrtException {
        Frame scaled = frame.resize(INPUT_SIZE, INPUT_SIZE);
        int count = scaled.pixels.length;
        float[] input = new float[3 * count];
        for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - 8 * channel;
            for (int i = 0; i < count; i++) {
                float value = ((scaled.pixels[i] >> shift) & 255) / 255f;
                input[channel * count + i] = (value - MEAN[channel]) / STD[channel];
            }
        }
        long[] shape = {1, 3, INPUT_SIZE, INPUT_SIZE};
        try (OnnxTensor tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(input), shape);
             OrtSession.Result output = session.run(Collections.singletonMap("pixels", tensor))) {
            return ((float[][]) output.get(0).getValue())[0];
        }
    }

    private static float dot(float[] a, float[] b) {
        float sum = 0f;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return Math.max(-1f, Math.min(1f, sum));
    }

    private static Frame comparison(Frame reference, Frame query) {
        Frame pair = new Frame(420, 224, new int[420 * 224]);
        java.util.Arrays.fill(pair.pixels, 0xffeeeeee);
        paste(pair, reference, (210 - reference.width) / 2);
        paste(pair, query, 210 + (210 - query.width) / 2);
        return pair;
    }

    private static void paste(Frame pair, Frame image, int x) {
        int y = (pair.height - image.height) / 2;
        for (int row = 0; row < image.height; row++) {
            System.arraycopy(image.pixels, row * image.width, pair.pixels, (y + row) * pair.width + x, image.width);
        }
    }

    @Override
    public synchronized void close() throws IOException {
        if (closed) return;
        closed = true;
        qwen.close();
        try {
            session.close();
        } catch (OrtException failure) {
            throw new IOException("Failed to close DINOv2", failure);
        }
    }
}
