# Aventyr

Aventyr помогает диспетчеру оценить дорожные условия по имеющимся наблюдениям и распознавать ориентиры по кадрам камеры. В репозитории два модуля. Оба обрабатывают данные локально.

| Модуль | Что делает |
| --- | --- |
| [Распознавание ориентиров](landmark-recognizer/README.txt) | Android-библиотека для вызова из Kotlin. DINOv2-small ищет ближайший эталон, Qwen3.5‑0.8B проверяет совпадение. |
| [Оценка маршрута](route_verdict.py) | Python CLI сопоставляет варианты маршрута с сообщениями и зонами опасности. На выходе — предварительная оценка и ID наблюдений, на которых она основана. |

## Распознавание ориентиров на Android

1. Скачайте [берлинскую сборку для Android ARM64](https://github.com/Mneeeeeew/Aventyr/releases/tag/berlin-android-v1.0.0). В ZIP входят два AAR, локальные модели и папка `pack/` с эталонами.
2. Подключите AAR в Android Studio и настройте упаковку нативных библиотек и доступ к `127.0.0.1`. Минимальная версия — Android 8.0, API 26. [Инструкция по подключению](landmark-recognizer/README.txt)
3. Скопируйте `pack/` в каталог файлов приложения. Создайте один экземпляр движка на серию кадров и вызывайте его из фонового потока. [Пример на Kotlin](landmark-recognizer/IntegrationExample.kt)

```kotlin
val recognizer = AventyrLandmarks(context, packDir)
val result = recognizer.recognize(bitmap)
val landmarkId = result.landmarkId
// Вызовите recognizer.close(), когда обработка кадров завершена.
```

`landmarkId` заполнен при статусе `MATCH`. Для берлинского каталога используйте `segmentId = null`. После заполнения поля `segments` в каталоге можно передать ID сегмента, чтобы сузить поиск. [Формат и настройки](landmark-recognizer/README.txt) · [Берлинский каталог](berlin/pack/catalogue.json)

В каталоге по четыре эталона для Колонны Победы (`VICTORY_COLUMN`), Бранденбургских ворот (`BRANDENBURG_GATE`) и церкви Святой Марии (`MARIENKIRCHE`). [Исходные номера фото и разметка проверки](berlin/pack/NOTES.txt)

## Оценка маршрутов на Windows

Для запуска с локальной моделью нужны Python 3.11+, Windows-сборка `llama.cpp` в `work/landmark-check/qwen/runtime/` и веса Qwen3.5‑0.8B в GGUF. Путь к весам можно передать через `--weights`. [Сборки llama.cpp](https://github.com/ggml-org/llama.cpp/releases) · [Веса Qwen3.5‑0.8B](https://huggingface.co/ggml-org/Qwen3.5-0.8B-GGUF)

```powershell
python route_verdict.py --lang en --help
python route_verdict.py --routes routes.json --evidence observations.json --weights .\models\Qwen3.5-0.8B-Q4_0.gguf --output verdict.json
```

Передайте свои маршруты в JSON или GeoJSON и наблюдения в JSON. Форматы описаны в справке команды. Для проверки пересечений с полигонами опасности в GeoJSON используйте `--sentinel` и установите `Shapely`. Готовый отчёт содержит одну из оценок `avoid`, `caution`, `clear` или `review` для каждого маршрута. [Реализация и форматы входных данных](route_verdict.py)

## Результаты проверки

На CPU ноутбука распознаны **6 из 6** берлинских кадров с ориентиром и отклонены **3 из 4** кадров без цели. В одном кадре произошла ложная детекция Бранденбургских ворот. Медиана составила **1,34 с** на кадр. Замеры на Galaxy M34 ещё впереди. [Результаты по кадрам](berlin/validation/desktop-results.tsv)
