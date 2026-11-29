# Aventyr

[English](#english) · [Українська](#українська)

## English

Aventyr helps dispatchers assess road conditions from available observations and recognize landmarks in camera frames. The modules process data locally.

| Module | What it does |
| --- | --- |
| [Android navigation](android/) | Uses the Berlin map and road graph offline, checks GNSS fixes, recognizes landmarks in local photos, and opens route-assessment reports. |
| [Landmark recognition](landmark-recognizer/) | Android library callable from Kotlin. DINOv2-small finds the closest reference image and Qwen3.5‑0.8B verifies the match. |
| [Route assessment](route_verdict.py) | Python CLI compares route alternatives against reports and hazard areas. It returns a preliminary assessment and the observation IDs behind it. |
| [Aventyr AIR](air_capture.py) | Captures aerial photos and their metadata for local road inspection. The bundled simulation runs through the same capture and analysis pipeline. |

### Offline demo on a phone

1. Install `Aventyr-Berlin-ARM64.apk` on an ARM64 phone with Android 8.0 or newer. The pilot APK has a debug signature. The offline Berlin map, road graph, reference photos, and recognition models are included. [Download the pilot release](https://github.com/Mneeeeeew/Aventyr/releases/tag/berlin-pilot-v0.1.0)
2. Give Aventyr precise location permission to demonstrate GNSS. If GNSS becomes unavailable, select a departure point on the map. In **Evidence**, take or choose a photo to identify a possible landmark for manual orientation. Allow about 0.8 GB of additional space for the first recognition run.
3. To show the route assessment, copy `routes.json` to the phone and open it with **Evidence → Open Aventyr report**. [Sample Berlin report](berlin/validation/routes.json)

The phone demo runs offline on its own. Use the Windows package to generate new route assessments or run Aventyr AIR. The web release includes `Aventyr.html` for the offline browser demo. [Android build instructions](android/README.md)

### Landmark recognition on Android

The Android app bundles local recognition on its Evidence tab. For SDK integration outside the app, use the library workflow below.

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

### Aventyr AIR and drone integration

The capture CLI accepts PNG, JPEG, or WebP images with a frame ID, a capture time with a time zone, and a camera or ground-station identifier. You can attach WGS84 coordinates and route or road-edge IDs. The route evaluator uses the supplied IDs to associate observations with routes. GPS coordinates travel with the frame in the JSON report.

Run the Berlin simulation on Windows with Python 3.11+, Pillow, and the Windows `llama.cpp` runtime in `work/landmark-check/qwen/runtime/`. Place `Qwen3-VL-2B-Instruct-Q4_0.gguf` and `mmproj-Qwen3-VL-2B-Instruct-Q8_0.gguf` in `work/landmark-check/qwen/2b/`. [llama.cpp releases](https://github.com/ggml-org/llama.cpp/releases) · [Qwen weights](https://huggingface.co/unsloth/Qwen3-VL-2B-Instruct-GGUF/blob/main/Qwen3-VL-2B-Instruct-Q4_0.gguf) · [Vision projector](https://huggingface.co/ggml-org/Qwen3-VL-2B-Instruct-GGUF/blob/main/mmproj-Qwen3-VL-2B-Instruct-Q8_0.gguf)

```powershell
python -m pip install Pillow
python air_capture.py replay work/air-replay
python air_capture.py analyze work/air-replay --frame Aventyr_Air_03 --lang en --output work/air-replay/report.json
```

The replay stores ten simulated aerial frames. The example runs local inference on frame 03. In the tested run, Qwen flagged possible flooding and the route report cited that frame for a preliminary warning.

For a camera integration, call `record_frame()` from the device adapter or run `python air_capture.py capture --help` to ingest exported photos. Pass `--routes routes.json` to `analyze` to assess routes using the supplied route or road-edge IDs. The integration has been exercised with replayed frames. Hardware validation is pending. [Capture implementation and CLI examples](air_capture.py)

### Validation

The November pilot passed two runs of 33 Android JVM tests, including mock-location flags, abrupt coordinate jumps, stale fixes, and route invalidation after GNSS loss. Windows CPU recognition matched **6 of 6** original landmark frames and rejected **41 of 41** frames without a catalogue landmark across three sets. It matched **5 of 6** dimmed variants. Phone and RF validation remain pending. [Test scope and results](berlin/validation/PILOT.md)

## Українська

Aventyr допомагає диспетчерам оцінювати дорожні умови за наявними спостереженнями та розпізнавати орієнтири на кадрах із камери. Модулі обробляють дані локально.

| Модуль | Що робить |
| --- | --- |
| [Навігація Android](android/) | Використовує офлайн-карту й дорожній граф Берліна, перевіряє позиції GNSS, розпізнає орієнтири на фото та відкриває звіти про маршрути. |
| [Розпізнавання орієнтирів](landmark-recognizer/) | Android-бібліотека для виклику з Kotlin. DINOv2-small знаходить найближче еталонне зображення, а Qwen3.5‑0.8B перевіряє збіг. |
| [Оцінювання маршрутів](route_verdict.py) | Консольний застосунок на Python зіставляє варіанти маршрутів із повідомленнями та зонами небезпеки. Повертає попередню оцінку й ідентифікатори спостережень, на яких вона ґрунтується. |
| [Aventyr AIR](air_capture.py) | Приймає аерокадри з метаданими для локального огляду доріг. Запис і аналіз демонстраційних кадрів відбуваються за тією ж схемою. |

### Офлайн-демонстрація на телефоні

1. Установіть `Aventyr-Berlin-ARM64.apk` на телефон ARM64 з Android 8.0 або новішим. APK пілотної збірки має налагоджувальний підпис. Офлайн-карта Берліна, дорожній граф, еталонні фото та моделі розпізнавання входять до APK. [Завантажити пілотний випуск](https://github.com/Mneeeeeew/Aventyr/releases/tag/berlin-pilot-v0.1.0)
2. Для демонстрації GNSS надайте дозвіл на точне місцерозташування. У разі втрати GNSS виберіть точку відправлення на карті. На вкладці **Evidence** зробіть або виберіть фото, щоб визначити ймовірний орієнтир для ручної навігації. Для першого розпізнавання залиште близько 0,8 ГБ додаткового вільного місця.
3. Щоб показати оцінку маршрутів, скопіюйте `routes.json` на телефон і відкрийте його через **Evidence → Open Aventyr report**. [Приклад берлінського звіту](berlin/validation/routes.json)

Демонстрація на телефоні працює самостійно та офлайн. Пакет Windows потрібен для створення нових оцінок маршрутів і запуску Aventyr AIR. Файл `Aventyr.html` з вебзбірки відкриває офлайн-демонстрацію в браузері. [Інструкція зі збирання Android](android/README.md)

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

### Aventyr AIR та інтеграція з БПЛА

Консольний модуль приймає зображення у форматі PNG, JPEG або WebP з ідентифікатором кадру, часом знімання з часовим поясом та ідентифікатором камери або наземної станції. Можна додати координати WGS84 та ідентифікатори маршрутів або ребер дорожнього графа. За переданими ідентифікаторами модуль оцінювання прив’язує спостереження до маршрутів. GPS-координати зберігаються разом із кадром у звіті JSON.

Для запуску берлінської симуляції у Windows потрібні Python 3.11+, Pillow та збірка `llama.cpp` у каталозі `work/landmark-check/qwen/runtime/`. Розмістіть `Qwen3-VL-2B-Instruct-Q4_0.gguf` і `mmproj-Qwen3-VL-2B-Instruct-Q8_0.gguf` у каталозі `work/landmark-check/qwen/2b/`. [Збірки llama.cpp](https://github.com/ggml-org/llama.cpp/releases) · [Ваги Qwen](https://huggingface.co/unsloth/Qwen3-VL-2B-Instruct-GGUF/blob/main/Qwen3-VL-2B-Instruct-Q4_0.gguf) · [Візуальний проєктор](https://huggingface.co/ggml-org/Qwen3-VL-2B-Instruct-GGUF/blob/main/mmproj-Qwen3-VL-2B-Instruct-Q8_0.gguf)

```powershell
python -m pip install Pillow
python air_capture.py replay work/air-replay
python air_capture.py analyze work/air-replay --frame Aventyr_Air_03 --lang uk --output work/air-replay/report.json
```

Команда `replay` записує десять симульованих аерокадрів. У прикладі локальна модель аналізує кадр 03. Під час перевірки Qwen виявила ймовірне підтоплення, а звіт послався на цей кадр у попередженні щодо маршруту.

Для підключення камери викликайте `record_frame()` з адаптера пристрою або перегляньте `python air_capture.py capture --help`, щоб імпортувати експортовані фото. Передайте `--routes routes.json` команді `analyze`, щоб оцінити маршрути за вказаними ідентифікаторами маршрутів або ребер. Інтеграцію перевірено на симульованих кадрах. Перевірка з обладнанням ще попереду. [Реалізація та приклади команд](air_capture.py)

### Результати перевірки

Листопадова пілотна збірка двічі пройшла 33 JVM-тести Android. Перевірено позначені Android тестові позиції, різкі стрибки координат, застарілі позиції та скидання маршруту від пристрою після втрати GNSS. На CPU Windows розпізнавач правильно визначив орієнтири на **6 із 6** вихідних кадрів, відхилив **41 із 41** кадру без орієнтира з каталогу в трьох наборах і розпізнав **5 із 6** затемнених варіантів. Перевірка на телефоні та з радіосигналом ще попереду. [Умови й результати перевірки](berlin/validation/PILOT.md)
