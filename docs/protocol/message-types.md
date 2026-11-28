# Message Types

All types are `kotlinx.serialization` sealed interfaces with a `type` discriminator. Status values
are serialized by enum name: `NEUTRAL`, `GOT_IT`, `UNSURE`, `LOST`.

## Application protocol

### `ClientMessage` (student → teacher)

| Type | Fields | Meaning |
|---|---|---|
| `join` | `roomCode: String`, `clientId: String = ""` | Ask to enter a room. `clientId` is a random per-install/session identifier used to recognise returning students and to enforce blocks |
| `set_status` | `status: Status` | Report the student's current understanding |

### `ServerMessage` (teacher → student)

| Type | Fields | Meaning |
|---|---|---|
| `joined` | `participantId`, `topicName: String?`, `nickname: String` | Join accepted. `topicName` is the active topic, if any |
| `status_accepted` | `cooldownMs: Long` | Status recorded; the next answer is allowed after this delay |
| `rejected` | `reason: String`, `retryAfterMs: Long = 0` | Request refused. A positive `retryAfterMs` is a cooldown hint |
| `topic_changed` | `topicName: String` | The teacher started a new topic; clear the previous answer |
| `room_closed` | `reason: String = "ended"` | The lesson ended; the student is returned to the join screen |
| `removed` | `reason: String = "removed"` | The teacher removed/blocked the student |

### Rejection reasons

| Reason | Cause |
|---|---|
| `Wrong room code.` | `normalizeCode(roomCode)` does not match the room |
| `This lesson has ended.` | Join attempted after `endLesson()` |
| `You were removed from this room.` | `clientId` is blocked |
| `This room is locked by the teacher.` | New student while locked (returning students still allowed) |
| `This room is full.` | Active participants reached `maxStudents` |
| `join first` | `set_status` before `join` |
| `too soon` | Cooldown not elapsed; includes `retryAfterMs` |
| `no active topic` | No topic is running |
| `unknown participant` | Connection is not mapped to a participant |
| `bad message` | Local host could not decode the frame |

## Relay envelope

### `HostFrame` (teacher → relay)

| Type | Fields | Meaning |
|---|---|---|
| `register` | `code: String` | Claim a room code. Sent on connect and whenever the code changes |
| `to` | `conn: String`, `payload: String` | Send an application message to one student |
| `all` | `payload: String` | Send an application message to every student in the room |
| `close` | `conn: String` | Close one student connection |

### `RelayFrame` (relay → teacher)

| Type | Fields | Meaning |
|---|---|---|
| `registered` | `ok: Boolean`, `reason: String = ""` | Result of `register` |
| `from` | `conn: String`, `payload: String` | A student application message |
| `gone` | `conn: String` | A student disconnected |

### Relay close codes

| Code | Reason | Meaning |
|---|---|---|
| `4404` | `no such room` | Student joined a code with no registered host |
| `4429` | `refused` | Host/student refused by a rate limit |
| `4429` | `slow down` | Student exceeded the message window |

## Relay limits

Defined at the top of `relay/src/main/kotlin/org/medali/pulseroom/relay/Main.kt`:

| Limit | Value |
|---|---|
| Application message length | 2,000 chars |
| Students per room | 500 |
| Rooms per relay | 200 |
| Failed joins per IP per minute | 40 (then blocked for 120 s) |
| Connections per IP per minute | 300 |
| Student connections per IP | 200 |
| Host connections per IP | 3 |
| Messages per student per window | 20 per 10 s |

## Field defaults

Fields with defaults may be absent on the wire:

- `ClientMessage.Join.clientId` → `""`
- `ServerMessage.Joined.nickname` → `""`
- `ServerMessage.Rejected.retryAfterMs` → `0`
- `ServerMessage.RoomClosed.reason` → `"ended"`
- `ServerMessage.Removed.reason` → `"removed"`
- `RelayFrame.Registered.reason` → `""`
