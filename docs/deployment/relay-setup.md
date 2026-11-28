# Relay Setup

The relay is a small Ktor CIO server that forwards messages between an online teacher and their
students. It keeps rooms in memory and stores nothing.

## Run locally

```bash
./gradlew :relay:run
```

Defaults:

| Setting | Value |
|---|---|
| Port | `8787` (`RELAY_PORT`) |
| Bind address | `0.0.0.0` |
| Health endpoint | `GET /health` → `ok` |

Override with environment variables:

```bash
PORT=9000 BIND=127.0.0.1 ./gradlew :relay:run
```

Verify:

```bash
curl http://localhost:8787/health
```

Expected output: `ok`.

## Point an app at a local relay

- **Desktop (hybrid room):** set `PULSE_RELAY_URL=ws://localhost:8787` before launching.
- **Android:** the teacher room uses `DEFAULT_RELAY_URL` from `RelayProtocol.kt`. To use a local
  relay during development, change that constant or run a TLS proxy in front of the relay.
- **Students:** under **Advanced** on the join screen, enter the relay base URL
  (for example `ws://192.168.1.20:8787`). The app appends `/join/<code>`.

Local development uses `ws://`; production should use `wss://` so student traffic is encrypted.

## Build a distribution

```bash
./gradlew :relay:installDist
./gradlew :relay:distZip
```

- `relay/build/install/relay/bin/relay` — start script with dependencies.
- `relay/build/distributions/relay-<version>.zip` — portable archive.

Run the installed script:

```bash
relay/build/install/relay/bin/relay
```

On Windows use `relay.bat`.

## How rooms work

1. The teacher opens `/host` and sends `register` with the room code.
2. The relay stores `code → HostRoom` in a `ConcurrentHashMap`.
3. Students open `/join/<code>`; the relay attaches their channel to that room.
4. Host `to`/`all` frames are forwarded to student channels; student payloads come back as `from`.
5. When the host socket closes, the room is removed and all students are closed.

A code can only be registered by one host at a time. Re-registering the same code from the same
host connection is allowed (used when the room code changes).

## Limits

The relay enforces per-IP and per-room limits (see
[message types](../protocol/message-types.md#relay-limits)). Defaults are sized for a single school
or a small deployment:

- 200 rooms
- 500 students per room
- 3 hosts per IP
- 200 student connections per IP
- 300 connections per IP per minute
- 20 messages per student per 10 seconds

Adjust the constants in `relay/.../Main.kt` if you operate at a different scale.
