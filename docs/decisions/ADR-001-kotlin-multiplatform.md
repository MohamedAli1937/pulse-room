# ADR-001: Kotlin Multiplatform with Compose for Android and Desktop

- Status: Accepted
- Recorded: 2026-11-28 (written after the fact; see the convention in the ADR index)

## Context

Pulse Room needs two kinds of clients:

- **Teachers** want a larger screen, a keyboard, and the ability to host a room directly on the local network. That points at a desktop application.
- **Students** join from phones in class. That points at Android.

Both clients share almost all behaviour: room codes, the WebSocket protocol, cooldown rules, statistics, report generation,and most of the UI. The project is also small and maintained by a single developer, so duplicating protocol and domain logic in two codebases would be expensive and error-prone.

## Decision

Use **Kotlin Multiplatform** with a shared `:shared` module containing:

- `engine`: protocol, room state, statistics, export, and transports (no Compose).
- `org.medali.pulseroom.ui`: Compose Multiplatform screens and theme shared by both apps.

Platform modules stay thin:

- `:androidApp` wires Android services (QR scanner, FileProvider export, SharedPreferences).
- `:desktopApp` adds the embedded Ktor server, the UDP discovery responder, and `java.util.prefs` settings.
- `:relay` is a separate JVM server for online rooms.

Platform differences are expressed with `expect`/`actual` for file storage, locking, date/time, and LAN discovery.

## Alternatives considered

### Separate native Android and desktop apps

- Best platform integration and smallest binaries.
- Requires two implementations of the protocol, cooldowns, stats, and reports.
- Rejected: the duplication cost dominates for a small team.

### Flutter or a web client

- Single codebase and easy distribution.
- Would still need a separate host server for LAN rooms; the desktop server and relay would remain Kotlin/JVM.
- Rejected: two languages and two toolchains for no clear gain.

### Web-only app with a hosted backend

- No installs for students.
- Conflicts with the local-first goal: offline LAN rooms, no accounts, and lesson data staying on the teacher's device.
- Rejected: requires cloud infrastructure and changes the privacy model.

### Compose Multiplatform for iOS as well

- Technically possible with the same shared module.
- No iOS requirement and no iOS test devices.
- Deferred rather than rejected; the shared layer does not prevent it.

## Consequences

Positive:

- One implementation of the protocol, room rules, statistics, and reports.
- UI primitives and theme are shared, so Android and Desktop stay visually consistent.
- A new platform can reuse `engine` without touching the protocol.

Negative:

- The shared module carries Android and JVM actuals that are byte-identical (file storage, locking, date/time, discovery).
- Compose Multiplatform and AGP versions must move together.
- Desktop-only features (local server, discovery responder) live outside the shared module and cannot be reused by the Android app as-is.
- Some platform capabilities (QR scanning, file export) require interfaces plus per-platform implementations.