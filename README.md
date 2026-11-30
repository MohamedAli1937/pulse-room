<p align="center">
  <img src="brand/banner-1280x400.png" alt="Pulse Room: See how your class is following, live." width="1000">
</p>

# Pulse Room

**See how your class is following, live.**

Pulse Room is a classroom feedback tool built with Kotlin Multiplatform. Students join a room with an
8-character code or a QR link and tap one of three answers: **Got it**, **Unsure** or **Lost**. The
teacher sees live counts and a stacked timeline, and gets a report when the lesson ends.

Built for the [Kotlin Multiplatform Contest](https://kotlinconf.com/contest/). One shared Kotlin
codebase runs on **Android**, **Desktop (JVM)** and a small **Ktor relay server**.

## Why

Asking "does everyone follow?" in a classroom usually gets silence, because raising a hand to say
"I'm lost" is hard. Pulse Room makes it one tap. There are no accounts, nicknames are random, and the
teacher sees the class as a whole.

## Features

- **Live view:** counts per answer, a stacked timeline of the last two minutes, and topics the teacher
  starts and ends during the lesson.
- **Cooldown:** each student can answer again after a configurable interval (default 30 s), so the
  timeline reflects changes of mind but not spam.
- **Three ways to host:** a LAN room on the Desktop (embedded Ktor server, QR code, UDP discovery), an
  online room through the relay (also from Android), or a hybrid room that does both at once.
- **Classroom controls:** lock the room, set a capacity, remove or block a participant, and get a
  warning when many students join in a burst.
- **Reports:** KPIs, mood and attendance charts, hardest and easiest topic, confusion and recovery,
  and "quick answers" produced by deterministic on-device rules (no AI, no network). Export to
  Markdown or HTML (print to PDF).
- **History:** past lessons are stored as JSON on the teacher's device, with search and delete.
- **Settings:** light, dark or system theme, accent colour, text size and a colour-blind-safe palette.
- **Demo mode:** 24 simulated students and an autoplay lesson, so every screen can be seen on one
  device without a network.

## Demo & Screenshots

- **Demo video (3:32):** [watch on YouTube](https://youtu.be/I5mAAkybVsA) or play the local copy in [`docs/assets/demo/demo.mp4`](docs/assets/demo/demo.mp4).

  https://github.com/user-attachments/assets/32393712-2040-4687-95af-af511f4eecc4

### Desktop (JVM)

| Home | Create / Teacher Room | Lesson Report |
|---|---|---|
| ![Desktop Home](docs/assets/screenshots/jvm/home.png) | ![Desktop Teacher Room](docs/assets/screenshots/jvm/create.png) | ![Desktop Report](docs/assets/screenshots/jvm/stats.png) |

| Student Join | Lesson History | Settings |
|---|---|---|
| ![Desktop Join](docs/assets/screenshots/jvm/join.png) | ![Desktop History](docs/assets/screenshots/jvm/history.png) | ![Desktop Settings](docs/assets/screenshots/jvm/settings.png) |

### Android

| Home (Light) | Home (Dark) | Student Join |
|---|---|---|
| ![Android Home](docs/assets/screenshots/android/home.png) | ![Android Home Dark](docs/assets/screenshots/android/home-dark.png) | ![Android Join](docs/assets/screenshots/android/join.png) |

| Teacher Room | Report Overview | Report Charts |
|---|---|---|
| ![Android Teacher Room](docs/assets/screenshots/android/create.png) | ![Android Report 1](docs/assets/screenshots/android/stats1.png) | ![Android Report 2](docs/assets/screenshots/android/stats2.png) |

## Try it in two minutes

You need **JDK 17 or newer** (21 recommended). The first Gradle run downloads dependencies and is slow.

**No build needed:** download the signed [Android APK or Windows installer (EXE / MSI)](https://github.com/MohamedAli1937/pulse-room/releases/latest), plus SHA-256 checksums.

```bash
git clone https://github.com/MohamedAli1937/pulse-room.git
cd pulse-room
./gradlew :desktopApp:run          # Windows: gradlew.bat :desktopApp:run
```

1. On the start screen, open the **demo**. It simulates 24 students and plays three topics (Fractions, Equations, Graphs) at 6x speed.
2. When the lesson ends, the **report** opens. Try the charts, the quick answers and the export.
3. Open **History** to see the lesson that was just saved. Demo sessions are not saved, so use a real room (below) to create history.

### With two devices (a real room)

1. Desktop: start a **local** room. The room code, QR code and connection address appear on screen.
2. Android: install the app (see below), enter the code or scan the QR. The app finds the host by QR address, typed address or UDP discovery, and assigns you a random nickname.
3. Desktop: start a topic. Android: tap **Got it**, **Unsure** or **Lost**. The counts and timeline update live; tapping again before the cooldown ends shows a countdown.
4. Desktop: try **lock**, **remove** and **block** on the participant list, then **End lesson**.

Both devices must be on the same Wi-Fi with client isolation off and the firewall open. If that is not possible, use an online room (below) or see [networking](docs/deployment/networking.md).

### Online and hybrid rooms

Android teacher rooms always use the relay. Desktop can use it too through a **hybrid** room. The default relay is a self-hosted instance running on an **Orange Pi 5 Max** exposed via **Tailscale Funnel** (see `DEFAULT_RELAY_URL` in `shared/src/commonMain/kotlin/engine/RelayProtocol.kt`). To use your own:

```bash
./gradlew :relay:run                                   # relay on http://localhost:8787
PULSE_RELAY_URL=ws://localhost:8787 ./gradlew :desktopApp:run
```

The join screen has an **Advanced** field for a custom relay or host. Details are in
[relay setup & deployment](docs/deployment/relay.md).

## Run on every target

| Target | Command | Notes |
|---|---|---|
| Desktop (Windows, macOS, Linux) | `./gradlew :desktopApp:run` | `:desktopApp:hotRun --auto` for hot reload |
| Desktop installer | `./gradlew :desktopApp:packageDistributionForCurrentOS` | MSI, DMG or DEB under `desktopApp/build/compose/binaries/` |
| Android | `./gradlew :androidApp:installDebug` | Needs a device or emulator; minSdk 24 |
| Relay server | `./gradlew :relay:run` | `GET /health` returns `ok` |
| All tests | `./gradlew build` | Includes tests and Android lint |

**Android prerequisites:** Android SDK with API 37, and a `local.properties` file in the repository root:

```properties
sdk.dir=/path/to/Android/sdk        # Windows: C:\\Android\\Sdk
```

QR scanning uses the Google Code Scanner, which needs Google Play services. Without it, type the code instead. More detail: [setup & build](docs/development/setup.md).

## How Kotlin Multiplatform is used

```
┌──────────────────────────────────────────────────────┐
│ :shared (Kotlin Multiplatform, Android + JVM)        │
│  engine: protocol, room rules, stats, export, clients│
│  ui: Compose Multiplatform screens and theme         │
├───────────────┬───────────────────┬──────────────────┤
│ :androidApp   │ :desktopApp       │ :relay           │
│ QR scan,      │ Ktor LAN server,  │ Ktor WebSocket   │
│ file export   │ UDP discovery     │ router (JVM)     │
└───────────────┴───────────────────┴──────────────────┘
```

- **Shared:** the wire protocol, room and cooldown rules, statistics, report generation, the student client, the relay client and the whole Compose UI live in `:shared/commonMain`. The relay server reuses the same protocol types.
- **Platform code:** `expect`/`actual` for file storage, locking, date/time and LAN discovery. Platform modules only wire services (QR scanner, file export, settings, the embedded LAN server).
- **Measured share:** ~88.0% of client code in `shared/commonMain` (3682 of 4182 non-blank, non-comment Kotlin lines across `shared/commonMain`, platform `actual`s, `androidApp`, and `desktopApp`).

Why this shape: see [ADR-001](docs/decisions/ADR-001-kotlin-multiplatform.md).

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin |
| UI | Compose Multiplatform, Material 3 |
| Networking | Ktor (client WebSockets, CIO server) |
| Serialization | kotlinx.serialization (JSON) |
| QR codes | qrose (render), Google Code Scanner (Android scan) |
| Build | Gradle, Android Gradle Plugin |
| Targets | Android (minSdk 24), JVM Desktop, JVM relay |

Exact versions are in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Privacy and design principles

- No student accounts: the room code is the only access control, and nicknames are random.
- The live teacher view shows aggregate counts, not who chose which answer.
- Local-first: lessons are JSON files on the teacher's device and nothing is uploaded afterwards.
- The relay does not parse or store answers. Payloads are not end-to-end encrypted.
- No AI or cloud dependency: quick answers are deterministic rules in `engine/Coach.kt`.

## Documentation

Start at [`docs/README.md`](docs/README.md). Highlights: [architecture overview](docs/architecture/overview.md), [protocol](docs/protocol/communication.md), [room lifecycle](docs/protocol/room-lifecycle.md), [testing](docs/development/testing.md) and [known issues](docs/development/known-issues.md).

## Contest checklist

| Requirement | Status |
|---|---|
| Kotlin Multiplatform on at least two platforms | Android and Desktop, plus a JVM relay |
| Created for the contest, single author | First commit 2026-11-21, author Mohamed Ali |
| Not a template or a library | A complete app with its own server |
| README and instructions for all targets | This file and `docs/` |
| Author essay | [`essay.md`](essay.md) |
| Open-source licence in `LICENSE` | MIT |
| English | Yes |

## Licence and credits

[MIT](LICENSE). Built with Kotlin, Compose Multiplatform, Ktor, kotlinx.serialization and qrose.
The Inter typeface is used under the SIL Open Font License. QR scanning on Android uses Google
Code Scanner.
