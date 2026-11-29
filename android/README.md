# Aventyr Android

Build `android/app` with the Gradle wrapper and the Android SDK configured. The checked-in `android-import-temp` directory records the original import. The root `settings.gradle.kts` builds `app`.

The Berlin map and road graph are Git LFS assets. Run `git lfs pull` before building. Stage the following files in `android/landmark-deps`.

- Build `aventyr-landmark.aar` with [build_aar.py](../landmark-recognizer/tools/build_aar.py). Use the same llama.cpp ARM64 runtime and ONNX Runtime 1.28.0 as the Berlin library package.
- Copy `onnxruntime-android-1.28.0.aar` from the Berlin library package.
- Copy the Berlin library package's `pack` directory to `assets/landmark-pack`. Use [the current catalogue](../berlin/pack/catalogue.json) in place of the catalogue from the initial package.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

The APK supports ARM64 devices on Android 8.0 and later. The Evidence tab accepts a camera photo or an existing image and can display a route conclusion from a local Aventyr JSON report. During GNSS loss, set the start of a route on the map. Landmark matches provide a reference for manual orientation.
