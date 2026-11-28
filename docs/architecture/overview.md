# Architecture Overview

Pulse Room is a classroom feedback tool. A teacher opens a room, students join with an 8-character code or a QR link, and during the lesson they tap one of three answers:

- **Got it**
- **Unsure**
- **Lost**

The teacher sees live counts and a stacked timeline, then gets a report when the lesson ends.
Reports and lesson history are stored on the teacher's device.

## Design goals

- **No student accounts.** Joining needs only the room code; nicknames are generated at random.
- **Private by default.** The live teacher view shows aggregate counts and random nicknames, not who chose which answer. Per-participant events exist only in the local lesson file, because reports need them to compute recovery and attendance.
- **Works offline on a LAN.** The Desktop app can host a room directly over Wi-Fi.
- **Works across networks.** An optional relay server carries rooms over the internet.
- **Local-first history.** Lessons are JSON files on disk; nothing is uploaded after the lesson.

## Runtime components

| Component | Runs on | Role |
|---|---|---|
| Android app | Phone / tablet | Teacher (online rooms) or student |
| Desktop app | Windows / macOS / Linux | Teacher (LAN, online, or hybrid room) or student |
| Relay server | Any JVM host | Routes messages between online hosts and students |
| Shared module | Compiled into both apps | Protocol, room state, statistics, Compose UI |

## Topologies

### 1. Local room (Desktop teacher, same Wi-Fi)

```
student app ──WebSocket ws://<lan-ip>:8765/ws──┐
student app ──WebSocket ws://<lan-ip>:8765/ws──┤
                                               ▼
                                    Desktop app (teacher)
                                    ├─ Ktor CIO server
                                    ├─ UDP discovery responder
                                    └─ LessonHost (room state)
```

Students find the host either by scanning the QR code (which embeds the address), by typing the address, or through UDP discovery on the local network.

### 2. Online room (Android or Desktop teacher)

```
student app ──wss://relay/join/<code>──┐
student app ──wss://relay/join/<code>──┤
                                       ▼
                                  Relay server
                                  (in-memory rooms)
                                       ▲
teacher app ──wss://relay/host─────────┘
```

The relay does not parse or store answers. It forwards payloads between the host connection and the student connections registered for a code. The payloads are plain JSON inside TLS, not end-to-end encrypted, so whoever operates the relay could read them.

### 3. Hybrid room (Desktop teacher)

The Desktop app can run both transports at once through `CompositeTransport`: a local Ktor server for students on the same Wi-Fi and a relay connection for students elsewhere. Both feed the same `LessonHost`, so every student appears in one room.

## Layer map

```
┌─────────────────────────────────────────────┐
│ Compose UI (shared)                         │
│ PulseApp · TeacherScreen · StudentScreen    │
│ ReportScreen · HistoryScreen · Settings     │
├─────────────────────────────────────────────┤
│ Domain + protocol (shared/engine)           │
│ LessonHost · Room · Stats · Export · Coach  │
├─────────────────────────────────────────────┤
│ Transports                                  │
│ LocalKtorTransport (Desktop)                │
│ RelayTransport (shared)                     │
│ CompositeTransport (Desktop hybrid)         │
├─────────────────────────────────────────────┤
│ Platforms                                   │
│ Android app · Desktop app · Relay server    │
└─────────────────────────────────────────────┘
```

## Technology

Versions are a snapshot; `gradle/libs.versions.toml` is the source of truth.

| Area | Choice |
|---|---|
| Language | Kotlin 2.4.21 |
| UI | Compose Multiplatform 1.12.2, Material 3 |
| Networking | Ktor 3.6.1 (client WebSockets, CIO server) |
| Serialization | kotlinx.serialization JSON |
| QR codes | qrose (render), Google Code Scanner (Android scan) |
| Build | Gradle 9.5.1, AGP 9.1.1 |
| Targets | Android (minSdk 24), JVM Desktop |

## Deliberate non-goals

- No user accounts, cloud sync, or server-side lesson storage.
- No per-student analytics or ranking.
- No LLM/AI features. "Quick answers" are deterministic heuristics in `engine/Coach.kt`.
- No iOS target yet. It is deferred, not rejected (see
  [ADR-001](../decisions/ADR-001-kotlin-multiplatform.md)).
