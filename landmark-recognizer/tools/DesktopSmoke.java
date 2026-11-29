package ua.aventyr.landmark;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

public final class DesktopSmoke {
    public static void main(String[] args) throws Exception {
        if (args.length != 4) throw new IllegalArgumentException("Usage: pack fixtures llama-server cache");
        File fixture = new File(args[1]);
        File executable = new File(args[2]);
        File cache = new File(args[3]);
        DesktopCodec codec = new DesktopCodec();
        try (LandmarkRecognizer engine = new LandmarkRecognizer(new File(args[0]), executable, cache, codec,
                LandmarkRecognizer.DEFAULT_MIN_SIMILARITY, LandmarkRecognizer.DEFAULT_MIN_MARGIN)) {
            List<String> cases = Files.readAllLines(new File(fixture, "expected.tsv").toPath(), StandardCharsets.UTF_8);
            int correctPositive = 0;
            int correctNegative = 0;
            int positive = 0;
            int negative = 0;
            List<Long> timings = new ArrayList<>();
            LandmarkRecognizer.Frame first = codec.read(new File(fixture, cases.get(0).split("\t")[0]));
            LandmarkRecognizer.Result outside = engine.recognize(first, "OUTSIDE_DEMO_CATALOGUE");
            if (outside.status != LandmarkRecognizer.Status.NO_CANDIDATE || outside.landmarkId != null) {
                throw new AssertionError("Segment filtering leaked a landmark");
            }
            File warmupFile = new File(fixture, "warmup.png");
            LandmarkRecognizer.Result warmup = engine.recognize(warmupFile.isFile() ? codec.read(warmupFile) : first, null);
            System.out.println("warmup\t" + warmup.status + "\t" + warmup.elapsedMs);
            System.out.println("frame\texpected\treturned\tstatus\tsimilarity\tmargin\tms");
            for (String row : cases) {
                String[] fields = row.split("\t");
                LandmarkRecognizer.Frame frame = codec.read(new File(fixture, fields[0]));
                LandmarkRecognizer.Result result = engine.recognize(frame, null);
                if (result.status == LandmarkRecognizer.Status.QWEN_UNAVAILABLE) {
                    throw new AssertionError("Local Qwen failed; inspect " + new File(cache, "qwen.log"));
                }
                String actual = result.landmarkId == null ? "UNKNOWN" : result.landmarkId;
                if ("UNKNOWN".equals(fields[1])) {
                    negative++;
                    if (fields[1].equals(actual)) correctNegative++;
                } else {
                    positive++;
                    if (fields[1].equals(actual)) correctPositive++;
                }
                timings.add(result.elapsedMs);
                System.out.println(String.join("\t", fields[0], fields[1], actual, result.status.name(),
                        String.valueOf(result.similarity), String.valueOf(result.margin), String.valueOf(result.elapsedMs)));
            }
            Collections.sort(timings);
            int mid = timings.size() / 2;
            double median = timings.size() % 2 == 0 ? (timings.get(mid - 1) + timings.get(mid)) / 2.0 : timings.get(mid);
            System.out.printf("correct_positive=%d/%d correct_negative=%d/%d median_ms=%.1f%n",
                    correctPositive, positive, correctNegative, negative, median);
            if (correctPositive != positive || correctNegative != negative) {
                throw new AssertionError("Unexpected landmark recognition results");
            }
        }
    }

    private static final class DesktopCodec implements LandmarkRecognizer.ImageCodec {
        @Override
        public LandmarkRecognizer.Frame read(File file) throws IOException {
            BufferedImage image = ImageIO.read(file);
            if (image == null) throw new IOException("Invalid image " + file);
            int width = image.getWidth();
            int height = image.getHeight();
            return new LandmarkRecognizer.Frame(width, height, image.getRGB(0, 0, width, height, null, 0, width));
        }

        @Override
        public byte[] jpeg(LandmarkRecognizer.Frame frame) throws IOException {
            BufferedImage image = new BufferedImage(frame.width, frame.height, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, frame.width, frame.height, frame.pixels, 0, frame.width);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
            try (ImageOutputStream output = ImageIO.createImageOutputStream(buffer)) {
                writer.setOutput(output);
                ImageWriteParam options = writer.getDefaultWriteParam();
                options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                options.setCompressionQuality(0.88f);
                writer.write(null, new IIOImage(image, null, null), options);
            } finally {
                writer.dispose();
            }
            return buffer.toByteArray();
        }
    }
}
