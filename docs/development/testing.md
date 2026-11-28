# Testing

All automated tests live in `shared/src/commonTest/kotlin/engine` and use `kotlin.test`. They run on
the JVM and on the Android host, so no emulator or device is required.

## Commands

| Command | Scope |
|---|---|
| `./gradlew :shared:jvmTest` | Desktop/JVM test run |
| `./gradlew :shared:testAndroidHostTest` | Android host test run |
| `./gradlew :shared:allTests` | Both of the above |
| `./gradlew :relay:test` | Relay unit tests |
| `./gradlew build` | Full build, including tests and lint |

HTML reports are written under `shared/build/reports/tests/`.

## Test inventory

| File | Covers |
|---|---|
| `CodesTest` | Code formatting/normalization, alphabet safety, join-link round trip, invalid input |
| `ProtocolTest` | `ClientMessage` JSON round trip |
| `RelayProtocolTest` | `HostFrame` and `RelayFrame` JSON round trips |
| `RoomTest` | Cooldown enforcement, status without a topic, topic rollover and wait reset |
| `TimelineTest` | Lost→Got-it transitions, late joiners, leavers, leave-and-return gaps |
| `StatsTest` | Per-topic confusion/recovery, hardest/easiest topic, attendance buckets, JSON export |
| `CoachTest` | Quick-answer wording for hardest topic, next-time advice, no-confusion case |
| `ExportTest` | Markdown content, HTML escaping, safe export file names |
| `LessonRepositoryTest` | Newest-first summaries, delete, distinct recent names |
| `LessonHostTest` | Join validation, cooldowns, reconnects, locking, capacity, removal/blocking, burst alerts, snapshots, join links |

`relay/src/test/kotlin/.../RateLimiterTest.kt` covers the relay's sliding-window rate limiter and
`X-Forwarded-For` handling.

`TestFixtures.kt` provides `sampleSnapshot()`, the shared lesson fixture used by the export and
repository tests.

## Test patterns

### Deterministic time

`LessonHost` accepts a `now: () -> Long` lambda. Tests advance a local counter instead of sleeping:

```kotlin
private var t = 0L
val host = LessonHost(now = { t }, floodJoins = floodJoins)
t += 20_000
```

### In-memory storage

`MemoryLessonStorage` implements `LessonStorage` for repository tests; production uses
`FileLessonStorage`.

### Fake transport

`LessonHostTest.FakeTransport` records sent messages, broadcasts, closed connections, and addresses.
It lets tests drive `host.onMessage(...)` and assert on replies without a network.

### Pure statistics

`Stats.kt`, `Timeline.kt`, and `Export.kt` are pure functions over `LessonSnapshot`, so report tests
build a fixture and assert on strings/numbers directly.

## What is not covered

- No UI tests (Compose screens are not instrumented).
- No device/instrumentation tests; `androidDeviceTest` is configured but empty.
- Relay tests cover only rate limiting and client-IP parsing; WebSocket routing is tested manually.
- No network tests for `LocalKtorTransport` or `RelayTransport`.

When adding logic, prefer putting it in a pure `engine` function so it can be covered by a
`commonTest` test with an injected clock.
