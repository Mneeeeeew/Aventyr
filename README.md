# Aventyr

[English](#english) · [Українська](#українська)

## English

Aventyr helps dispatchers assess road conditions from available observations and recognize landmarks in camera frames. Both modules process data locally.

| Module | What it does |
| --- | --- |
| [Landmark recognition](landmark-recognizer/) | Android library callable from Kotlin. DINOv2-small finds the closest reference image and Qwen3.5‑0.8B verifies the match. |
| [Route assessment](route_verdict.py) | Python CLI compares route alternatives against reports and hazard areas. It returns a preliminary assessment and the observation IDs behind it. |

### Landmark recognition on Android

1. Download the [Berlin build for Android ARM64](https://github.com/Mneeeeeew/Aventyr/releases/tag/berlin-android-v1.0.0). The ZIP includes both AARs, local models, and the `pack/` directory with the reference images.
2. Add both AARs to the app module. Set `minSdk = 26` and use `arm64-v8a`. Enable `packaging.jniLibs.useLegacyPackaging` so Android extracts the native runtime. Set the app's `android:networkSecurityConfig` to `@xml/aventyr_loopback`, or allow cleartext traffic to `127.0.0.1` in your existing config. [Loopback configuration](landmark-recognizer/android/aventyr_loopback.xml)
3. Copy `pack/` to the app's files directory. Open one recognizer for a sequence of frames, use it on a background thread, and close it when processing ends. [Kotlin example](landmark-recognizer/IntegrationExample.kt)

```kotlin
val recognizer = AventyrLandmarks(context, packDir)
val result = recognizer.recognize(bitmap)
val landmarkId = result.landmarkId
// Call recognizer.close() when frame processing ends.
```

`landmarkId` is populated when the status is `MATCH`. Use `segmentId = null` with the bundled Berlin catalog. Once `segments` is populated, passing a segment ID narrows the search. The catalog includes four reference images each for the Victory Column (`VICTORY_COLUMN`), Brandenburg Gate (`BRANDENBURG_GATE`), and St. Mary's Church (`MARIENKIRCHE`). [Berlin catalog](berlin/pack/catalogue.json)

### Route assessment on Windows

To run with a local model, use Python 3.11+, place the Windows `llama.cpp` build in `work/landmark-check/qwen/runtime/`, and supply Qwen3.5‑0.8B GGUF weights through `--weights`. [llama.cpp releases](https://github.com/ggml-org/llama.cpp/releases) · [Qwen3.5‑0.8B weights](https://huggingface.co/ggml-org/Qwen3.5-0.8B-GGUF)

```powershell
python route_verdict.py --lang en --help
python route_verdict.py --lang en --routes routes.json --evidence observations.json --weights .\models\Qwen3.5-0.8B-Q4_0.gguf --output verdict.json
```

Supply routes in JSON or GeoJSON and observations in JSON. The command's help describes the input formats. Install `Shapely` and pass `--sentinel` to check intersections with GeoJSON hazard polygons. The report returns `avoid`, `caution`, `clear`, or `review` for each route. [Implementation and input formats](route_verdict.py)

The report includes a short `conclusion` for the screen and a `conclusion` for each route. Route conclusions use the observations cited by the assessment. Generate the JSON with the CLI, read it off the UI thread, and bind it to the Android view on the main thread. Omit `routeId` to display the overall conclusion. [Kotlin adapter](landmark-recognizer/RouteConclusionView.kt)

```kotlin
RouteConclusionView.bind(conclusionTextView, reportJson, routeId = selectedRouteId)
```

### Validation

On a laptop CPU, the recognizer matched **6 of 6** Berlin frames containing a landmark and rejected **3 of 4** frames without one. It incorrectly identified Brandenburg Gate in one frame. Median processing time was **1.34 s** per frame. A Galaxy M34 benchmark is pending. [Per-frame results](berlin/validation/desktop-results.tsv)

## Українська

Aventyr допомагає диспетчерам оцінювати дорожні умови за наявними спостереженнями та розпізнавати орієнтири на кадрах із камери. Обидва модулі обробляють дані локально.

| Модуль | Що робить |
| --- | --- |
| [Розпізнавання орієнтирів](landmark-recognizer/) | Android-бібліотека для виклику з Kotlin. DINOv2-small знаходить найближче еталонне зображення, а Qwen3.5‑0.8B перевіряє збіг. |
| [Оцінювання маршрутів](route_verdict.py) | Консольний застосунок на Python зіставляє варіанти маршрутів із повідомленнями та зонами небезпеки. Повертає попередню оцінку й ідентифікатори спостережень, на яких вона ґрунтується. |

### Розпізнавання орієнтирів на Android

1. Завантажте [берлінську збірку для Android ARM64](https://github.com/Mneeeeeew/Aventyr/releases/tag/berlin-android-v1.0.0). У ZIP є два файли AAR, локальні моделі та папка `pack/` з еталонними зображеннями.
2. Додайте обидва AAR до модуля застосунку. Установіть `minSdk = 26` і використовуйте `arm64-v8a`. Увімкніть `packaging.jniLibs.useLegacyPackaging`, щоб Android розпакував нативні бібліотеки. Укажіть `@xml/aventyr_loopback` у `android:networkSecurityConfig` застосунку або дозвольте незашифрований трафік до `127.0.0.1` у поточній конфігурації. [Конфігурація локального з’єднання](landmark-recognizer/android/aventyr_loopback.xml)
3. Скопіюйте `pack/` до каталогу файлів застосунку. Відкрийте один екземпляр розпізнавача на серію кадрів, викликайте його у фоновому потоці та закрийте після обробки. [Приклад на Kotlin](landmark-recognizer/IntegrationExample.kt)

```kotlin
val recognizer = AventyrLandmarks(context, packDir)
val result = recognizer.recognize(bitmap)
val landmarkId = result.landmarkId
// Викличте recognizer.close() після завершення обробки кадрів.
```

Поле `landmarkId` заповнюється за статусу `MATCH`. Для берлінського каталогу використовуйте `segmentId = null`. Після заповнення поля `segments` можна передати ідентифікатор ділянки, щоб звузити пошук. Каталог містить по чотири еталонні зображення Колони Перемоги (`VICTORY_COLUMN`), Бранденбурзьких воріт (`BRANDENBURG_GATE`) і церкви Святої Марії (`MARIENKIRCHE`). [Берлінський каталог](berlin/pack/catalogue.json)

### Оцінювання маршрутів у Windows

Для запуску з локальною моделлю використовуйте Python 3.11+, розмістіть збірку `llama.cpp` для Windows у `work/landmark-check/qwen/runtime/` і передайте шлях до ваг Qwen3.5‑0.8B у форматі GGUF через `--weights`. [Збірки llama.cpp](https://github.com/ggml-org/llama.cpp/releases) · [Ваги Qwen3.5‑0.8B](https://huggingface.co/ggml-org/Qwen3.5-0.8B-GGUF)

```powershell
python route_verdict.py --lang uk --help
python route_verdict.py --lang uk --routes routes.json --evidence observations.json --weights .\models\Qwen3.5-0.8B-Q4_0.gguf --output verdict.json
```

Передайте маршрути у форматі JSON або GeoJSON і спостереження у форматі JSON. Формати вхідних даних описано в довідці команди. Для перевірки перетинів із полігонами небезпеки в GeoJSON установіть `Shapely` і додайте параметр `--sentinel`. Звіт повертає `avoid`, `caution`, `clear` або `review` для кожного маршруту. [Реалізація та формати вхідних даних](route_verdict.py)

У звіті є короткий `conclusion` для екрана та окремий `conclusion` для кожного маршруту. Висновки щодо маршрутів ґрунтуються на спостереженнях, на які спирається оцінка. Згенеруйте JSON консольною командою, прочитайте його у фоновому потоці та передайте до Android-компонента в головному потоці. Для загального висновку опустіть `routeId`. [Адаптер Kotlin](landmark-recognizer/RouteConclusionView.kt)

```kotlin
RouteConclusionView.bind(conclusionTextView, reportJson, routeId = selectedRouteId)
```

### Результати перевірки

На CPU ноутбука розпізнавач правильно визначив орієнтир на **6 із 6** берлінських кадрів і відхилив **3 із 4** кадрів без цілі. На одному кадрі він помилково визначив Бранденбурзькі ворота. Медіанний час обробки — **1,34 с** на кадр. Вимірювання на Galaxy M34 ще попереду. [Результати за кадрами](berlin/validation/desktop-results.tsv)
