package ua.aventyr.landmark;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Owns one local llama.cpp instance for the lifetime of the recognizer. */
final class LocalQwen implements Closeable {
    private static final String MODEL_ID = "aventyr-qwen";
    private static final String PROMPT = "The left photo shows a reference landmark. The right photo is a new street image. "
            + "Is that exact landmark clearly visible in the right photo? "
            + "Reply YES only for a matching structure or distinctive architectural detail. Reply NO if absent or uncertain. "
            + "Return only YES or NO.";

    private final File executable;
    private final File cache;
    private final File weights;
    private final File vision;
    private final String key = UUID.randomUUID().toString();
    private Process process;
    private int port;

    LocalQwen(File executable, File cache, File models) {
        this.executable = executable;
        this.cache = cache;
        this.weights = new File(models, "qwen3.5-0.8b-q4_0.gguf");
        this.vision = new File(models, "qwen3.5-0.8b-mmproj-q8_0.gguf");
    }

    boolean matches(byte[] jpeg) throws IOException, JSONException {
        start();
        String dataUrl = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg);
        JSONArray inputs = new JSONArray()
                .put(new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", dataUrl)))
                .put(new JSONObject().put("type", "text").put("text", PROMPT));
        JSONObject body = new JSONObject().put("model", MODEL_ID).put("temperature", 0)
                .put("max_tokens", 8).put("reasoning_effort", "none")
                .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", inputs)));
        try {
            JSONObject response = call("/v1/chat/completions", body, 25_000);
            String answer = response.getJSONArray("choices").getJSONObject(0).getJSONObject("message")
                    .getString("content").trim().toUpperCase(Locale.ROOT);
            return "YES".equals(answer) || "YES.".equals(answer);
        } catch (IOException | JSONException failure) {
            close();
            throw failure;
        }
    }

    private void start() throws IOException, JSONException {
        if (process != null && process.isAlive()) return;
        if (!executable.isFile() || !weights.isFile() || !vision.isFile()) {
            throw new IOException("Qwen runtime, weights or vision encoder is missing");
        }
        if (!cache.isDirectory() && !cache.mkdirs()) throw new IOException("Cannot create Qwen cache " + cache);
        try (ServerSocket reserve = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            port = reserve.getLocalPort();
        }
        ProcessBuilder start = new ProcessBuilder(executable.getAbsolutePath(),
                "--model", weights.getAbsolutePath(), "--mmproj", vision.getAbsolutePath(), "--alias", MODEL_ID,
                "--host", "127.0.0.1", "--port", Integer.toString(port), "--api-key", key,
                "--ctx-size", "2048", "--parallel", "1", "--n-gpu-layers", "0", "--no-mmproj-offload",
                "--reasoning", "off", "--no-webui", "--threads", "4", "--threads-batch", "4");
        File lib = executable.getCanonicalFile().getParentFile();
        start.environment().put("LD_LIBRARY_PATH", lib.getAbsolutePath());
        start.directory(cache);
        start.redirectErrorStream(true);
        start.redirectOutput(new File(cache, "qwen.log"));
        process = start.start();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(35);
        try {
            while (process.isAlive() && System.nanoTime() < deadline) {
                try {
                    JSONArray models = call("/v1/models", null, 750).getJSONArray("data");
                    if (models.length() != 0 && MODEL_ID.equals(models.getJSONObject(0).getString("id"))) return;
                } catch (IOException ignored) {
                    // llama.cpp returns 503 until the model is loaded.
                }
                Thread.sleep(150);
            }
            throw new IOException("Qwen startup failed. See " + new File(cache, "qwen.log"));
        } catch (InterruptedException failure) {
            close();
            Thread.currentThread().interrupt();
            throw new IOException("Qwen startup interrupted", failure);
        } catch (IOException | JSONException failure) {
            close();
            throw failure;
        }
    }

    private JSONObject call(String path, JSONObject body, int readTimeout) throws IOException, JSONException {
        URL url = new URL("http://127.0.0.1:" + port + path);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(1_000);
        connection.setReadTimeout(readTimeout);
        connection.setRequestProperty("Authorization", "Bearer " + key);
        try {
            if (body != null) {
                byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setFixedLengthStreamingMode(data.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(data);
                }
            }
            int status = connection.getResponseCode();
            if (status != 200) throw new IOException("Qwen HTTP status " + status);
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4_096];
                int count;
                while ((count = input.read(chunk)) != -1) {
                    if (buffer.size() + count > 65_536) throw new IOException("Unexpected Qwen response size");
                    buffer.write(chunk, 0, count);
                }
                return new JSONObject(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally {
            connection.disconnect();
        }
    }

    @Override
    public void close() {
        if (process == null) return;
        Process old = process;
        process = null;
        old.destroy();
        try {
            if (!old.waitFor(2, TimeUnit.SECONDS)) old.destroyForcibly();
        } catch (InterruptedException ignored) {
            old.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }
}
