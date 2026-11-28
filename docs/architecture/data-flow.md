# Data Flow

## 1. Teacher state

`LessonHost` is the single source of truth for a room.

```
Room (topics, events, presence)
        │  mutate inside locked(lock)
        ▼
LessonHost.publish()
        │
        ▼
MutableStateFlow<TeacherState>
        │
        ▼
TeacherScreen: session.host.state.collectAsState()
```

Every mutating call (`startTopic`, `setLocked`, `remove`, `endLesson`, …) takes the host lock,
updates `Room`, then publishes an immutable `TeacherState` snapshot. The UI never reads `Room`
directly.

`TeacherState` contains the room code, current topic, counts, participant list, blocked list,
connection status lines, interval, limits, and flags (`ended`, `joinBurst`).

## 2. Student join and status

```
StudentScreen
   │ client.connect(code, manualHost, link, relayOverride)
   ▼
PulseClient
   ├─ QR link hosts (if any)
   ├─ manual host + port (optional)
   ├─ localhost on HOST_PORTS
   ├─ UDP discovery (discoverHosts)
   └─ relay /join/{code}
        │
        ▼
   WebSocket text frame: ClientMessage.Join
        │
        ▼
LessonHost.handleJoin → Room.join → ServerMessage.Joined
```

After joining, a status tap becomes:

```
StudentScreen (pending = status)
   │ client.setStatus(status)
   ▼
ClientMessage.SetStatus
   │
   ▼
LessonHost.handleSetStatus → Room.setStatus
   ├─ Accepted  → StatusEvent added, cooldown reset → StatusAccepted(cooldownMs)
   ├─ TooSoon   → Rejected("too soon", retryAfterMs)
   ├─ No topic  → Rejected("no active topic")
   └─ Unknown   → Rejected("unknown participant")
```

`StudentScreen` shows a countdown from `cooldownMs`/`retryAfterMs`; the teacher screen updates as
soon as the next `TeacherState` is published.

## 3. Live timeline

The teacher screen keeps a small in-memory history:

- Every 2 seconds it appends `state.counts` (or `NEUTRAL = participants` when nobody answered yet).
- It keeps the last 60 samples and renders them with `drawStatusStack`.
- The report uses a different path: `buildTimeline` buckets the saved events at render time.

## 4. Ending a lesson and persisting

```
Teacher taps "End lesson"
   │
   ▼
LessonHost.endLesson()
   ├─ Room.endTopic(now)
   ├─ build LessonSnapshot (topics, events, participants, presence)
   ├─ exclude blocked/removed participants
   ├─ broadcast ServerMessage.RoomClosed
   └─ lastSnapshot = snapshot
   │
   ▼
PulseApp.TeacherHost
   ├─ LaunchedEffect(state.ended) → repository.save(...)
   └─ LessonRepository → LessonStorage (JSON file)
```

Saving is idempotent per session (`saved` flag). Closing the room after at least one topic also
calls `endLesson()` before saving, so partial lessons are kept. Demo sessions are never saved.

## 5. History and report

```
HistoryScreen
   └─ LessonRepository.summaries()
        ├─ storage.ids()
        ├─ load + JSON decode
        └─ LessonRecord.summary() → sorted by startedAtMs desc
   │
   ▼
ReportScreen(snapshot)
   ├─ reportData(snapshot)      → stats + timelines + confusion/recovery
   ├─ MoodChart / AttendanceChart
   ├─ LocalCoach quick answers
   └─ ReportExporter
        ├─ reportToMarkdown
        └─ reportToHtml (print → PDF)
```

Statistics are derived, not stored. Changing `Stats.kt` changes historical reports too.

## 6. Transport data flow

### Local (Desktop)

```
Student WebSocket /ws
   ↕
LocalKtorTransport
   ├─ outboxes: connectionId → Channel<String>
   ├─ host.onMessage(connectionId, ClientMessage)
   └─ host.send / broadcast / close
   ↕
LessonHost
```

### Relay

```
Student WebSocket /join/{code}
   ↕
Relay server (rooms: code → HostRoom)
   ↕
Host WebSocket /host
   ↕
RelayTransport
   ├─ outbox: Channel<String> of HostFrame JSON
   ├─ watcher: registers the room code on change
   └─ host.onMessage(conn, ClientMessage)
   ↕
LessonHost
```

The relay wraps every application message:

- Host → relay: `HostFrame.To(conn, payload)` or `HostFrame.All(payload)`.
- Relay → host: `RelayFrame.From(conn, payload)` or `RelayFrame.Gone(conn)`.
- Relay → student: the raw payload string, forwarded unchanged.

### Hybrid (Desktop)

`CompositeTransport` holds `[LocalKtorTransport, RelayTransport]` and forwards `send`, `broadcast`,
and `close` to both. `LessonHost` sees one transport; connection IDs are unique across both because
they are random.

## 7. Demo flow

```
DemoSession
   ├─ LessonHost(now = simNow, demo = true)
   ├─ DemoTransport (records Removed)
   └─ DemoDirector
        ├─ 24 simulated participants with scripted arrivals/leaves
        ├─ random statuses weighted by topic number
        └─ autoplay: Fractions → Equations → Graphs → endLesson
```

Simulated time runs `speed` times faster than wall time (default 6×). The rest of the pipeline
(`Room`, `Stats`, `Report`) is the real one.

## 8. Concurrency

- Transports invoke `LessonHost` from Ktor/coroutine threads.
- `locked(lock)` (`synchronized` on JVM/Android) guards all `Room` and host mutations.
- `StateFlow` publishes immutable snapshots, so Compose recomposition never observes partial state.
- `RelayTransport` serializes writes through a single `Channel` and a dedicated writer coroutine.
