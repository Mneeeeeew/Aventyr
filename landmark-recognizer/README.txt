Aventyr Landmark Recognizer • Android ARM64
==========================================

The library accepts a Bitmap and returns a landmark ID. DINOv2-small compares
the frame with catalogue references and checks the similarity and margin.
Qwen3.5-0.8B verifies the closest reference using the two photos side by side.
Qwen starts on the first eligible frame and is reused for subsequent frames.

Kotlin / Android Studio integration
-----------------------------------

1. Copy both AARs from the archive to app/libs. Configure app/build.gradle.kts.

   dependencies {
       implementation(files("libs/aventyr-landmark.aar"))
       implementation(files("libs/onnxruntime-android-1.28.0.aar"))
   }
   android {
       defaultConfig {
           minSdk = 26
           ndk { abiFilters += "arm64-v8a" }
       }
       packaging {
           jniLibs {
               useLegacyPackaging = true
               keepDebugSymbols += "**/libaventyr_qwen_server.so"
           }
       }
   }

   Legacy packaging lets Android extract the executable to its native library
   directory. The library declares the INTERNET permission to communicate with
   the local Qwen process through 127.0.0.1.

2. Add android:networkSecurityConfig="@xml/aventyr_loopback" to the application
   in AndroidManifest.xml. If the app already uses a network configuration, add
   127.0.0.1 with cleartextTrafficPermitted="true" to that configuration. The
   supplied configuration allows HTTP on that address only. Frames are processed
   locally on the phone.

3. Copy the contents of pack/ into an app directory as regular files, for example
   File(context.filesDir, "aventyr-pack"). Pass that directory to open and pass an
   orientation-corrected Bitmap to recognize. See IntegrationExample.kt.

   val engine = AndroidLandmarkRecognizer.open(context, packDir)
   val result = engine.recognize(bitmap, segmentId)
   val id = result.landmarkId
   engine.close()

   Call open, recognize, and close on a worker thread. Reuse the recognizer for
   a series of frames and submit the newest frame once the previous one finishes.
   The landmark ID is present on MATCH. candidateId, similarity, and margin are
   available for diagnostics. QWEN_UNAVAILABLE indicates a verification runtime
   failure. The log is at context.cacheDir/aventyr-landmark-*/qwen.log.

Reference catalogue
-------------------

pack/catalogue.json contains version 1 and a landmarks array. Each landmark
has an id, optional name and min_similarity, a segments array, and photos named
relative to pack/references/. Multiple viewpoints can be supplied, and the closest
reference determines the score. Pass segmentId = null to search the whole
catalogue. A segment ID limits the search to landmarks assigned to that segment.

pack/NOTES.txt describes the reference and validation photos. The current defaults
are a cosine similarity of 0.55 and a margin of 0.05. The open(context, packDir,
minSimilarity, minMargin) overload sets application thresholds. A landmark's
optional min_similarity can raise the similarity threshold for that entry.

Components and validation
-------------------------

DINOv2-small (facebook/dinov2-small), ONNX opset 17, RGB input at 224×224.
ONNX Runtime Android 1.28.0.
Qwen3.5-0.8B Q4_0 and its Q8_0 vision encoder, ggml-org/Qwen3.5-0.8B-GGUF.
llama.cpp Android ARM64 CPU, build b12774.

validation/desktop-results.tsv records the Windows CPU run of the same Java
recognition core. Startup, latency, and recognition on phone footage require
separate device testing. Use recognised landmarks as references for orientation.
