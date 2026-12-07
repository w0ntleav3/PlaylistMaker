# Playlist Maker

Android-приложение для тех, кто любит находить музыку и собирать её под своё настроение. Здесь можно искать треки в iTunes, слушать превью и сохранять любимое в избранное или плейлисты.

Проект написан на Kotlin с Jetpack Compose и Material 3. Коллекции хранятся на устройстве, а сохранённые результаты поиска доступны даже без сети.

<p>
  <img src="docs/screenshots/search.png" width="240" alt="Главный экран поиска">
  <img src="docs/screenshots/history.png" width="240" alt="История прослушивания">
  <img src="docs/screenshots/player.png" width="240" alt="Плеер Media3">
  <img src="docs/screenshots/dark.png" width="240" alt="Тёмная тема">
</p>

## Возможности

- Поиск треков с задержкой 400 мс, отменой предыдущего запроса, состояниями загрузки/ошибки/пустого результата и повтором.
- История 20 последних открытых треков без дубликатов.
- Плеер Media3: превью, пауза, перемотка, обработка ошибок и остановка при уходе в фон.
- Избранное с реактивным обновлением списков.
- Создание и редактирование плейлистов с описанием и обложкой через системный Photo Picker.
- Просмотр состава, длительности, удаление композиций и плейлистов, экспорт списка через Android Sharesheet.
- Создание плейлиста прямо из плеера и защита от повторного добавления одного трека.
- Системная, светлая и тёмная темы; защита несохранённых изменений в редакторе.
- Локальные коллекции без интернета; последние 30 поисковых запросов доступны из кэша при недоступности сети.

## Стек

| Область | Технологии |
| --- | --- |
| UI | Jetpack Compose, Material 3, Navigation Compose, edge-to-edge |
| Состояние | ViewModel, StateFlow, SavedStateHandle, lifecycle-aware collection |
| Асинхронность | Kotlin Coroutines, Flow, structured concurrency |
| DI | Koin |
| Сеть | Retrofit, OkHttp, Gson, отдельные DTO и преобразование моделей |
| Хранение | Room, транзакции, внешние ключи, миграция 3 → 4, Preferences DataStore |
| Медиа и изображения | Media3 ExoPlayer, Coil, Photo Picker |
| Сборка | Kotlin 2, JDK 17, Gradle Kotlin DSL, version catalog, KSP, R8 |
| Качество | JUnit, coroutines-test, MockWebServer, Compose UI tests, Room integration tests, Android Lint |
| CI | GitHub Actions: JVM-тесты, Lint, debug/release, тесты на эмуляторе; Dependabot |

Версии зависимостей собраны в [version catalog](gradle/libs.versions.toml).

## Архитектура

```text
MainActivity → Compose screens → MusicViewModel → MusicRepository
                                      │                 │
                                 UserSettings       Retrofit + Room
                                      │
                                  DataStore
```

UI получает StateFlow и отправляет действия во ViewModel. Репозиторий управляет сетью и локальными коллекциями. Room — источник истины для избранного и плейлистов. Koin создаёт зависимости в Application. Плеер изолирован в PreviewPlayer и освобождает ресурсы вместе со своим экраном.

[Подробности решений и миграции](docs/ARCHITECTURE.md).

## Запуск

Нужны Android Studio с JDK 17 или новее, Android SDK Platform 36 и устройство/эмулятор Android 10+ (API 29). API-ключи и сервер не требуются.

1. Откройте корневую папку проекта в Android Studio.
2. Выберите Gradle JDK 17+ и дождитесь синхронизации зависимостей.
3. Запустите конфигурацию `app` на устройстве или эмуляторе.

Для командной строки настройте JAVA_HOME и ANDROID_HOME либо путь SDK в локальном `local.properties`. Этот файл не хранится в Git.

```powershell
# для Windows со стандартной установкой Android Studio
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat assembleDebug
```

## Проверки

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease
# если уже запущен эмулятор или подключено устройство
.\gradlew.bat connectedDebugAndroidTest
```

На macOS/Linux используйте `./gradlew` с теми же задачами.

JVM-тесты проверяют debounce, отмену и защиту от устаревших ответов, очистку запроса, повтор, восстановление SavedStateHandle, ошибки, кодирование параметров API, неполные DTO и форматирование длительности. Инструментальные тесты проверяют Room-транзакции, Long ID, уникальность, каскадное удаление, офлайн-кэш, лимит кэша, реальную миграцию 3 → 4 и сценарий создания/удаления плейлиста через Compose.

Отчёты: `app/build/reports`. Debug APK: `app/build/outputs/apk/debug/app-debug.apk`. Release собирается с R8 без подписи: ключ для публикации нужно настроить отдельно. CI начнёт выполняться после загрузки проекта на GitHub; артефакты и отчёты сохраняются в Actions.

[Результаты локальной проверки и границы тестирования](docs/VERIFICATION.md).

## Ограничения

- iTunes предоставляет ознакомительные превью, обычно до 30 секунд. Наличие трека и превью зависит от каталога и региона.
- Аудио не скачивается для офлайн-прослушивания. Обложки доступны без сети только при наличии в кэше изображений.
- Поиск запрашивает до 50 композиций. Облачной синхронизации и входа в аккаунт пока нет.
- В исходной базе старые плейлисты содержали только усечённые ID треков. При миграции восстанавливаются записи с доступными метаданными в избранном; остальные старые связи сохраняются в базе, но не отображаются как доступные композиции. Подробнее в документе об архитектуре.

## Автор

Карина · [GitHub](https://github.com/w0ntleav3/PlaylistMaker)
