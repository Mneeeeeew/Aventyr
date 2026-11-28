Aventyr Landmark Recognizer • Android ARM64
==========================================

Библиотека принимает Bitmap и возвращает ID ориентира. DINOv2-small сравнивает
кадр с эталонами из каталога, проверяет порог сходства и отрыв от следующего
кандидата. Qwen3.5-0.8B проверяет лучший эталон по одному изображению с парой
фотографий. Qwen запускается при первом подходящем кадре и переиспользуется.

Интеграция с Kotlin / Android Studio
-----------------------------------

1. Скопируйте два AAR из архива в app/libs. В app/build.gradle.kts добавьте:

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

   useLegacyPackaging нужен, чтобы Android извлёк исполняемый файл из APK
   в каталог нативных библиотек. Библиотека добавляет разрешение INTERNET
   для связи с локальным процессом Qwen через 127.0.0.1.

2. В AndroidManifest.xml приложения добавьте к <application> атрибут
   android:networkSecurityConfig="@xml/aventyr_loopback". Если у приложения
   уже есть свой networkSecurityConfig, добавьте в него домен 127.0.0.1 с
   cleartextTrafficPermitted="true". Готовый конфиг в AAR разрешает HTTP
   только для этого адреса. Кадры обрабатываются локально на телефоне.

3. Поместите содержимое папки pack/ в отдельный каталог приложения с обычными
   файлами, например File(context.filesDir, "aventyr-pack"). Модели и фото
   читаются из этого каталога. Передайте его в open. Передавайте Bitmap с уже
   исправленной ориентацией. Пример вызова есть в IntegrationExample.kt.

   val engine = AndroidLandmarkRecognizer.open(context, packDir)
   val result = engine.recognize(bitmap, segmentId)
   val id = result.landmarkId
   engine.close()

   Вызывайте open, recognize и close в фоновом потоке. Открывайте один экземпляр
   на серию кадров и закрывайте при завершении работы. Передавайте самый свежий
   кадр, когда обработка предыдущего закончилась. Идентификатор заполнен только
   при MATCH. candidateId, similarity и margin доступны для диагностики.
   При проблеме с Qwen вернётся QWEN_UNAVAILABLE. Журнал запуска лежит в
   context.cacheDir/aventyr-landmark-*/qwen.log.

Каталог эталонов
----------------

pack/catalogue.json описывает поля version: 1 и landmarks: [...]. У записи
ориентира есть id, необязательный name, список segments и список файлов photos
относительно pack/references/. Можно добавить несколько ракурсов. Ориентиру
засчитывается его самый близкий эталон. При segmentId = null ищутся все записи,
а при переданном segmentId используются записи с этим ID в segments.

Список объектов и их ID лежит в pack/catalogue.json. В pack/NOTES.txt, если
он есть, перечислены исходные фотографии и условия проверки. Передавайте
segmentId = null, если для объектов ещё не заполнены сегменты маршрута.
Установленные пороги 0.55 по косинусному сходству и 0.04 по отрыву можно
изменить через перегрузку open(context, packDir, minSimilarity, minMargin).
Поле similarity содержит косинусное сходство векторов эталона и кадра.

Компоненты и замеры
-------------------

DINOv2-small (facebook/dinov2-small), ONNX opset 17, вход RGB 224×224.
ONNX Runtime Android 1.28.0.
Qwen3.5-0.8B Q4_0 и визуальный энкодер Q8_0, ggml-org/Qwen3.5-0.8B-GGUF.
llama.cpp Android arm64 CPU, сборка b12774.

validation/desktop-results.tsv содержит результаты запуска того же Java-ядра
на тестовых кадрах на Windows. На Galaxy M34 нужно отдельно проверить запуск,
задержку и качество на записи с телефона. Навигационный код принимает решение
об использовании результата с учётом сегмента и повторных наблюдений.
