# Project Structure & Modules

```
pulse-room/
├── androidApp/                  Android application
│   └── src/main/
│       ├── kotlin/org/medali/pulseroom/
│       │   ├── MainActivity.kt          entry point, service wiring
│       │   ├── AndroidExtras.kt         settings, file export, keep-screen-on
│       │   └── AndroidQrScanner.kt      Google Code Scanner adapter
│       ├── res/
│       │   ├── mipmap-*/                launcher icons (legacy PNG + adaptive)
│       │   ├── values/strings.xml       app_name = "Pulse Room"
│       │   └── xml/file_paths.xml       FileProvider paths for exports
│       └── AndroidManifest.xml
│
├── desktopApp/                  Compose Desktop application
│   ├── icons/                   installer icons: icon.ico (Windows), icon.icns (macOS), icon.png (Linux)
│   └── src/main/
│       ├── kotlin/org/medali/pulseroom/
│       │   ├── main.kt                  window, PlatformServices
│       │   ├── LocalKtorTransport.kt    embedded Ktor server + UDP discovery
│       │   ├── Network.kt               local IPv4 address ranking
│       │   ├── PrefsSettingsStore.kt    java.util.prefs settings
│       │   └── DesktopReportExporter.kt file chooser + save
│       └── resources/icon.png           window icon
│
├── relay/                       Relay server (JVM, Ktor CIO)
│   └── src/
│       ├── main/kotlin/org/medali/pulseroom/relay/
│       │   ├── Main.kt                  endpoints, rooms, forwarding, limits
│       │   └── RateLimiter.kt           sliding-window limiter, client IP parsing
│       └── test/kotlin/org/medali/pulseroom/relay/
│           └── RateLimiterTest.kt
│
├── shared/                      Kotlin Multiplatform library
│   └── src/
│       ├── commonMain/
│       │   ├── kotlin/engine/            protocol, room, stats, transports
│       │   ├── kotlin/org/medali/pulseroom/ui/   Compose UI
│       │   └── composeResources/         logo vectors, Inter font files
│       ├── androidMain/kotlin/engine/    Android actuals (file, lock, date, discovery)
│       ├── jvmMain/kotlin/engine/        JVM actuals (same four files)
│       ├── commonTest/kotlin/engine/     unit tests
│       ├── androidHostTest/              Android host test source set
│       └── jvmTest/                      Desktop test source set
│
├── brand/                       Brand masters (icons, logos, banner, BRAND.md)
├── docs/                        Documentation (brand assets live only in brand/)
│   └── assets/
│       ├── demo/                Demo video files
│       └── screenshots/         App screenshots for README and docs
├── essay.md                     Author essay (background and project story)
├── gradle/libs.versions.toml    Version catalog
├── build.gradle.kts             Root plugin declarations
├── settings.gradle.kts          Module includes and repositories
└── gradle.properties            JVM args, caches, AndroidX flags
```

## Modules

`settings.gradle.kts` includes four Gradle projects:

| Gradle path | Plugin | Output |
|---|---|---|
| `:shared` | Kotlin Multiplatform + Android KMP library + Compose | `.aar` (Android) and `.jar` (JVM) |
| `:androidApp` | Android application + Compose compiler | APK / AAB |
| `:desktopApp` | Kotlin JVM + Compose Desktop | Run task, MSI/DMG/DEB |
| `:relay` | Kotlin JVM + `application` | Executable distribution |

## `:shared`

### Source sets

| Source set | Contents |
|---|---|
| `commonMain` | All protocol, domain (`engine`), and Compose UI (`org.medali.pulseroom.ui`) code |
| `androidMain` | `actual` implementations for Android: file storage, locking, date/time, UDP discovery |
| `jvmMain` | The same `actual` implementations for the JVM |
| `commonTest` | Pure unit tests (run on both targets) |
| `androidHostTest` | Android host-test source set (currently no tests) |
| `jvmTest` | Desktop test source set (currently no tests) |

The four `actual` pairs in `androidMain` and `jvmMain` are byte-identical because both targets run on a JVM. They are kept separate on purpose so each target stays independent.

### `engine` — domain and protocol

| File | Responsibility |
|---|---|
| `Codes.kt` | Room code generation, normalization, formatting; `JoinLink` parsing |
| `Protocol.kt` | `ClientMessage` / `ServerMessage` wire types; host and discovery ports |
| `RelayProtocol.kt` | `HostFrame` / `RelayFrame` relay envelope types; default relay URL |
| `Room.kt` | Pure room state: topics, status events, presence, cooldowns |
| `LessonHost.kt` | Orchestrates `Room` + transport: join/status handling, removal, snapshots |
| `LessonController.kt` | `TeacherState`, `LessonSnapshot`, and the controller interface used by UI |
| `LessonRepository.kt` | Lesson storage interface, JSON repository, summaries, `expect FileLessonStorage` |
| `Stats.kt` | Per-topic and attendance statistics, insights |
| `Timeline.kt` | `Status`, `Topic`, `StatusEvent`, `Bucket`, timeline builder, display order/labels |
| `Presence.kt` | Presence intervals and `isPresentAt` |
| `Export.kt` | Markdown/HTML report generation, chart SVGs |
| `Coach.kt` | Deterministic "quick answers" computed from `LessonStats` |
| `PulseClient.kt` | Student WebSocket client; connection fallback and message flow |
| `RelayTransport.kt` | Host-side relay client; reconnects every 2 seconds |
| `CompositeTransport.kt` | Fans host messages out to several transports (local + relay) |
| `OnlineSession.kt` | Teacher session backed only by the relay (Android) |
| `Demo.kt` | `DemoSession`, simulated students, autoplay lesson |
| `TeacherSession.kt` | Minimal `host` + `stop()` session abstraction |
| `Nicknames.kt` | Random nickname pool |
| `QrScanner.kt` | Platform scanner interface |
| `ReportExporter.kt` | Platform export interface |
| `Lock.kt` | `expect fun locked(...)` for cross-platform synchronization |
| `Platform.kt` | `expect` date/time helpers and `currentTimeMillis` |
| `Discovery.kt` | `expect suspend fun discoverHosts()` for LAN discovery |

### `ui` — Compose Multiplatform

| File | Responsibility |
|---|---|
| `PulseApp.kt` | Navigation state machine, `PlatformServices`, app bar |
| `SetupScreen.kt` | Lesson name entry and recent names |
| `TeacherScreen.kt` | Room code/QR, live topic card, timeline, participants, parameters |
| `StudentScreen.kt` | Join form, status buttons, cooldown progress, reconnection |
| `ReportScreen.kt` | Lesson report: KPIs, charts, insights, export |
| `HistoryScreen.kt` | Past lessons, search, delete |
| `SettingsScreen.kt` | Theme mode, accent, text size, color-blind palette |
| `Components.kt` | `PulseCard`, `PulseSurface`, `Chip`, `Pill`, `MoodBar`, `StatusLegend`, `KpiTile`, `DonutPercent`, `PulseLogo`, `GearIcon` |
| `QuickAnswersCard.kt` | Report card wrapping `LocalCoach` |
| `Theme.kt` | `PulseTheme`, color schemes, typography, shapes, status palette, settings model |

## Platform apps & relay

- **`:androidApp`**: Teacher rooms always use `OnlineSession` (relay only); students can scan QR codes via `AndroidQrScanner`; exports use `FileProvider`; back press is wired via `teachingEffects`.
- **`:desktopApp`**: Offers **local** and **hybrid** (`CompositeTransport`) rooms; stores lessons under `~/.pulse-room/lessons`; `PULSE_RELAY_URL` overrides the relay URL for hybrid rooms.
- **`:relay`**: Small Ktor CIO server (`GET /health`, `WS /host`, `WS /join/{code}`) with an in-memory `code -> HostRoom` registry, opaque payload forwarding, rate limiting (see [message types](../protocol/message-types.md#relay-limits)), and 20 s ping / 40 s timeout.

## Naming conventions & generated directories

- `engine`: platform-independent logic, no Compose imports.
- `org.medali.pulseroom.ui`: Compose screens and reusable UI primitives.
- `org.medali.pulseroom` (in `androidApp` / `desktopApp`): entry points and platform adapters only.
- `**/build/`, `**/bin/`, `.gradle/`, `.kotlin/`, `.idea/`, `.vscode/`, and `local.properties` are generated or machine-local.
