# WaveGlass Player (Android)

Персональный музыкальный плеер для Android в стиле **Liquid Glass** с базой YouTube Music, поддержкой локальных треков, аналогом «Моей волны», видео-фоном (30–60 сек фрагмент клипа), офлайн-скачиванием и 10-полосным эквалайзером.

## Как собрать APK без ПК (через GitHub Actions)

1. Создайте новый (можно приватный) репозиторий на GitHub через браузер на телефоне.
2. Загрузите все файлы из этого архива в корень репозитория.
3. Перейдите во вкладку **Actions** в репозитории и запустите workflow **Build WaveGlass Debug APK** (он также запускается автоматически при каждом `push`).
4. Через 3–5 минут откройте завершённый запуск и в разделе **Artifacts** скачайте `WaveGlass-Player-Debug-APK`.
5. Распакуйте скачанный zip и установите `app-debug.apk` на телефон.

## Основные модули проекта
- `youtube/InnerTubeClient.kt` — поиск по YouTube Music, получение аудио- и video-only потоков, радио-очередь.
- `wave/MyWaveEngine.kt` — алгоритм «Моей волны» с учётом лайков, дослушиваний и скипов + смешивание с локальными треками.
- `player/VideoBackgroundPlayer.kt` — зацикленный 45-секундный фрагмент клипа без звука на фоне плеера.
- `player/EqualizerEngine.kt` — 10-полосный эквалайзер на базе `DynamicsProcessing` (Android 9+) / `Equalizer` + `BassBoost` + `Virtualizer`.
- `download/OfflineDownloadManager.kt` — скачивание треков в офлайн и экспорт в `Music/WaveGlass`.
- `ui/theme/LiquidGlass.kt` — модификатор живого размытия (Haze) и стеклянных бликов.
