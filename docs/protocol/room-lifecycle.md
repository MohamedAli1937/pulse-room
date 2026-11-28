# Room Lifecycle

## 1. Creating a room

`LessonHost` creates a `Room` at construction:

- A random 8-character code is generated once and never changes.
- `cooldownMs` defaults to 30,000 ms; `firstDelayMs` defaults to 20,000 ms.
- `setInterval(seconds)` sets `cooldownMs = seconds * 1000` and
  `firstDelayMs = min(seconds * 1000, 20_000)`.

The teacher sets the lesson name before the room starts. An empty name becomes `"Lesson"` in the
saved snapshot.

## 2. Joining

`LessonHost.handleJoin` validates in this order:

```
normalizeCode(roomCode) == room.code ?   no → Rejected("Wrong room code.")
lesson already ended?                    yes → Rejected("This lesson has ended.")
clientId is blocked?                     yes → Rejected("You were removed from this room.")
new participant and room locked?         yes → Rejected("This room is locked by the teacher.")
new participant and room full?           yes → Rejected("This room is full.")
otherwise                                → assign participant, Room.join, Joined
```

Details:

- A returning connection (same WebSocket) or a known `clientId` reuses the existing participant and
  bypasses the lock/capacity checks.
- New participants get a random nickname from `Nicknames.kt`.
- First join records `nextAllowedAt = now + firstDelayMs` and opens a presence interval.
- A participant who left and returns opens a new presence interval but keeps the existing cooldown.

## 3. Topics

- `startTopic(name)` ends the current topic (if any), creates `t<N>`, and resets every known
  participant's cooldown to `now + firstDelayMs`.
- The host broadcasts `ServerMessage.TopicChanged(name)` to all students.
- `currentTopic` is the last topic when its `endedAt` is `null`.

## 4. Status updates

`Room.setStatus(participantId, status, now)`:

| Condition | Result |
|---|---|
| Participant unknown | `UnknownParticipant` → `Rejected("unknown participant")` |
| No active topic | `NoActiveTopic` → `Rejected("no active topic")` |
| `now < nextAllowedAt` | `TooSoon(retryAfterMs)` → `Rejected("too soon", retryAfterMs)` |
| Otherwise | Append `StatusEvent`, set `nextAllowedAt = now + cooldownMs` → `StatusAccepted(cooldownMs)` |

Rejected early attempts increment the participant's `rejectedRequests` counter, which the teacher
screen displays.

## 5. Counts and presence

- `currentCounts()` counts only active participants (presence interval with `to == null`).
- Each participant contributes their latest status for the current topic, or `NEUTRAL` if they have
  not answered.
- With no topic, everyone counts as `NEUTRAL`.
- Presence intervals are closed on leave and reopened on return, so attendance statistics can
  distinguish late arrivals, early leavers, and rejoins.

## 6. Participant management

| Action | Effect |
|---|---|
| `remove(id)` | Send `Removed`, close the connection, close presence; the student may rejoin |
| `block(id)` | `remove` plus block the associated `clientId`; the student cannot rejoin |
| `unblock(id)` | Clear the block and the exclusion flag |
| `unblockAll()` | Clear all blocks and exclusions |
| `removeRecentJoins(minutes)` | Block and remove every member who joined within the window; clears the burst alert |

Blocked/removed participants are added to `excluded`, and `endLesson()` filters their events and
presence out of the snapshot.

## 7. Join-burst alert

`LessonHost` records join timestamps in a sliding window:

- Default threshold: 40 joins within 10 seconds (`floodJoins`, `floodWindowMs`).
- Reaching it sets `joinBurst = true`, which shows a warning card on the teacher screen.
- Locking the room, dismissing the alert, or removing recent joins clears it.

## 8. Disconnects and reconnects

- `onDisconnected(connectionId)` closes the participant's presence interval.
- If the same participant has a newer connection, the old connection's disconnect is ignored.
- Students retry while their screen is open; a reconnect with the same `clientId` restores the same
  participant and nickname.
- Relay connection IDs are ephemeral; the relay reports `Gone` when a student socket closes.

## 9. Ending a lesson

`endLesson()`:

1. Ends the active topic (unless already ended).
2. Marks the room as ended; new joins are rejected afterwards.
3. Builds a `LessonSnapshot`:
   - `name`, `startedAtMs`, `demo`
   - `topics` and `events` (excluding blocked participants)
   - `participants` and `presence` (excluding blocked participants)
4. Stores the snapshot as `lastSnapshot`.
5. Broadcasts `ServerMessage.RoomClosed`.

Calling it again returns an equivalent snapshot; the UI uses the first one for persistence.

## 10. Closing without ending

If the teacher closes the room after starting at least one topic, the UI calls `endLesson()` before
leaving, so the lesson is saved. If no topic was started, nothing is saved. Demo sessions are never
saved.

## 11. Demo lifecycle

`DemoSession` runs the real `LessonHost` with simulated time (`speed = 6` by default):

- 24 scripted participants arrive over the first 25 simulated seconds; some leave and return.
- Statuses are weighted per topic (first topic friendly, second harder, then mixed).
- Autoplay starts `Fractions`, `Equations`, and `Graphs`, then ends the lesson at about 11 simulated
  minutes.
- `DemoTransport` records `Removed` messages so simulated students stop when removed.
