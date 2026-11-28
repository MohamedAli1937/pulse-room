# Modules

## `:shared`

A Kotlin Multiplatform library consumed by both apps and by the relay. It is split into a domain
layer (`engine`) and a Compose UI layer (`org.medali.pulseroom.ui`).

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
| `Stats.kt` | Per-topic and attendance statistics, insights, JSON export |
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

## `:androidApp`

| File | Responsibility |
|---|---|
| `MainActivity.kt` | Builds `PlatformServices` for an online-only teacher room, sets Compose content |
| `AndroidExtras.kt` | `SharedPreferences` settings, `FileProvider` export, `KeepScreenOn` |
| `AndroidQrScanner.kt` | Google Code Scanner wrapper implementing `QrScanner` |

Android-specific behaviour:

- Teacher rooms always use the relay (`OnlineSession`); the app does not host a LAN server.
- Students can scan QR codes; Desktop cannot.
- Exports go through `FileProvider` and the system share/save sheet.
- Back press during a lesson is routed through `teachingEffects`.

## `:desktopApp`

| File | Responsibility |
|---|---|
| `main.kt` | Window setup, room options (local/hybrid), `PlatformServices` wiring |
| `LocalKtorTransport.kt` | Embedded Ktor CIO server on `/ws`, port fallback, UDP discovery, local addresses |
| `Network.kt` | Enumerates usable IPv4 addresses, filters virtual adapters, ranks LAN addresses |
| `PrefsSettingsStore.kt` | `java.util.prefs` implementation of `SettingsStore` |
| `DesktopReportExporter.kt` | `JFileChooser`-based export to Markdown/HTML |

Desktop-specific behaviour:

- Offers **local** and **hybrid** room options; hybrid uses `CompositeTransport`.
- Stores lessons under `~/.pulse-room/lessons`.
- The relay URL can be overridden with the `PULSE_RELAY_URL` environment variable for hybrid rooms.
- Window icon comes from `resources/icon.png`; installer icon from `icons/icon.ico`.

## `:relay`

A small Ktor CIO server:

| File | Responsibility |
|---|---|
| `Main.kt` | Endpoints, room registry, forwarding, limits |
| `RateLimiter.kt` | Sliding-window rate limiter and `pickClientIp` |

| Endpoint | Purpose |
|---|---|
| `GET /health` | Returns `ok` for uptime checks |
| `WS /host` | Teacher connection; registers a room code and forwards payloads |
| `WS /join/{code}` | Student connection; joins the room registered under `code` |

Responsibilities:

- In-memory room registry (`code -> HostRoom`), no persistence.
- Forwarding only: payloads are opaque strings between host and students.
- Rate limiting and abuse protection (see [message types](../protocol/message-types.md#relay-limits)).
- Heartbeats: 20 s ping period, 40 s timeout, 16 KB max frame.
