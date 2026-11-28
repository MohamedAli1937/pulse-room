# Communication

Pulse Room uses WebSocket text frames carrying JSON. There are two independent layers:

1. **Application protocol** — `ClientMessage` and `ServerMessage` between a student app and the teacher's `LessonHost`.
2. **Relay envelope** — `HostFrame` and `RelayFrame` between the teacher app and the relay server.

The relay never parses application messages; it forwards their JSON text unchanged.

## Endpoints

| Transport | Endpoint | Used by |
|---|---|---|
| Local host | `ws://<host>:<port>/ws` | Desktop teacher, LAN students |
| Relay host | `wss://<relay>/host` | Teacher app (online/hybrid) |
| Relay student | `wss://<relay>/join/<code>` | Students joining an online room |
| Relay health | `GET https://<relay>/health` | Uptime checks |
| Discovery | UDP `PULSE?` → `PULSE!<port>` | LAN students finding a Desktop host |

## Ports

| Constant | Values |
|---|---|
| `HOST_PORTS` | 8765, 9265, 7865, 11265, 21265 |
| `DISCOVERY_PORTS` | 8766, 9266, 7866, 11266, 21266 |
| `RELAY_PORT` | 8787 (default; overridable with `PORT`) |

The Desktop host tries `HOST_PORTS` in order and keeps the first free port. The discovery responder binds the matching UDP port from `DISCOVERY_PORTS`.

## Room codes and join links

- Codes are 8 characters from `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (no `I`, `O`, `0`, `1`).
- Display form is `XXXX-XXXX`; input is normalized by uppercasing and stripping non-alphanumerics.
- A join link encodes the code, up to three local addresses, and the host port:

  ```
  pulse://join?c=ABCD2345&h=192.168.1.20,10.0.0.5&p=8765
  ```

  A plain code is also accepted by `JoinLink.parse`.

## Student connection strategy

`PulseClient.connect` tries, in order:

1. Hosts embedded in a scanned QR link (if present), using the link's port.
2. A manually entered host (optional `host:port`; otherwise all `HOST_PORTS`).
3. `localhost` on all `HOST_PORTS` (Desktop students).
4. UDP discovery results, one port each.
5. The relay at `<relay>/join/<code>`.

The first attempt that receives a non-`Rejected` reply wins. Any `Rejected` first reply is treated as a failed attempt, and its reason is remembered so the UI can show the real cause instead of "not found".

## Framing

- One JSON object per WebSocket text frame.
- Binary frames are ignored.
- Default `Json` configuration: class discriminator is `type`; fields equal to their defaults may be omitted.
- Malformed JSON is dropped. The local host replies `Rejected("bad message")` when it cannot decode a client frame.

### Example: student join

```json
{"type":"join","roomCode":"ABCD2345","clientId":"9f3c1a7b2d4e6f80"}
```

### Example: status update

```json
{"type":"set_status","status":"GOT_IT"}
```

### Example: relay envelope

```json
{"type":"to","conn":"7d1e...","payload":"{\"type\":\"status_accepted\",\"cooldownMs\":30000}"}
```

## Reconnection

| Side | Behaviour |
|---|---|
| Student | Retries while the screen is open: 1.5 s after a clean attempt, 2.5 s after a failure; gives up after six consecutive failures and shows an error |
| Teacher relay | Reconnects every 2 s; re-registers the current room code; clears relay connection IDs |
| Teacher local | The embedded server stays up until the session stops |

A student who returns with the same `clientId` is mapped back to the same participant, provided the
teacher has not blocked that client.

## Timeouts and limits

| Setting | Value |
|---|---|
| Student HTTP connect timeout | 2 s |
| Relay ping period / timeout | 20 s / 40 s |
| Relay max frame size | 16 KB |
| Relay max application message | 2,000 characters |
| Local discovery listen window | 1.5 s |

## Security model

- There are no accounts or passwords. Possession of the room code is the only access control.
- The relay is intentionally public; it is a message router, not a trust boundary.
- Rate limits and short blocks protect the relay from brute-force joins and spam.
- LAN rooms use cleartext `ws://`; online rooms use TLS (`wss://`) terminated by the relay's proxy.
- Payloads are not end-to-end encrypted: the relay forwards them without storing or parsing them, but an operator of the relay could read them.
