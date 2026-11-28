# Coding Conventions

## Language and style

- Kotlin official code style (`kotlin.code.style=official`), following the [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html).
- 4-space indentation, trailing commas in multi-line parameter lists.
- Keep functions small and expression-oriented where it reads better.
- Prefer `val`; mutate only local, short-lived state.

## Package boundaries

| Package | May depend on | Must not depend on |
|---|---|---|
| `engine` | Kotlin stdlib, kotlinx, Ktor client | Compose |
| `org.medali.pulseroom.ui` | `engine`, Compose | Android/Desktop platform APIs |
| `org.medali.pulseroom` (apps) | `engine`, `ui`, platform SDKs | — |

Platform-specific behaviour enters `engine` only through `expect`/`actual` declarations (`FileLessonStorage`, `locked`, date/time, `discoverHosts`).

## Concurrency

- Guard shared mutable state with `locked(lock)`; never hold the lock across suspension points.
- Publish UI state through `StateFlow` with immutable data classes.
- Transports own their own coroutine scope and channels; `LessonHost` stays transport-agnostic.
- Use `Dispatchers.IO` for blocking I/O (sockets, files).

## Serialization

- Wire and persisted types are `@Serializable` data classes or sealed interfaces.
- Sealed wire types use `@SerialName` discriminators (`join`, `set_status`, `joined`, …).
- Decode untrusted input with `runCatching { ... }.getOrNull()` and ignore malformed frames.
- `Json` defaults are used for the wire; `LessonRepository` uses `ignoreUnknownKeys = true` so old files remain readable.

## Compose UI

### Theme

- Use `MaterialTheme.colorScheme`, `MaterialTheme.typography`, and `MaterialTheme.shapes`.
- Do not hard-code colors except for deliberate brand/status values (`StatusPalette`, QR white).
- Status colors come from `LocalStatusPalette`, which already handles dark mode and color-blind palettes.

### Reuse

Prefer existing primitives over new ones:

| Need | Use |
|---|---|
| Card container | `PulseCard` or `PulseSurface` |
| Collapsible section | `CollapsibleCard` |
| Selectable option | `Chip` / `ChoiceChips` |
| Small label | `Pill` |
| Status distribution | `MoodBar` / `drawStatusStack` |
| Status key | `StatusLegend` |
| Metric | `KpiTile` |
| Percentage ring | `DonutPercent` |

### Visual rules

- Flat surfaces, 1 dp hairlines, no shadows or gradients.
- Shapes: `small` (6 dp), `medium` (8 dp), `large` (12 dp).
- Card padding is 20 dp; inner spacing is 8–12 dp.
- Avoid decorative animation; only functional transitions (progress, dialogs) are used.
- Keep Android and Desktop layouts identical; adapt with `BoxWithConstraints`/`wide` flags rather than platform checks.

### State

- Hoist state to the screen composable; keep child composables stateless where practical.
- Use `remember` for local UI state and `rememberUpdatedState` for values read inside long-lived effects.
- Collect controller state with `collectAsState()`.

## Naming

- Screens: `XxxScreen`; shared primitives: `PulseCard`, `PulseSurface`, `PulseLogo`.
- Controller/host types: `LessonHost`, `LessonController`, `TeacherSession`.
- Wire types: `ClientMessage.*`, `ServerMessage.*`, `HostFrame.*`, `RelayFrame.*`.
- Test names read as sentences: `statusIsAcceptedOnlyAfterTheFirstDelay`.

## Error handling

- User-facing failures become `ServerMessage.Rejected(reason)` with a short sentence.
- Platform I/O is wrapped in `runCatching`; failures degrade gracefully (no crash).
- The app shows transport status lines through `host.reportStatus(...)` instead of throwing.

## Strings

- UI strings are inline English literals; there is no translation layer yet.
- Keep labels short and action-oriented ("Start", "End lesson", "Join").
- Avoid jargon in student-facing text; prefer "Got it / Unsure / Lost".

## Dependencies

- Add versions to `gradle/libs.versions.toml` and reference `libs.<alias>`.
- Avoid adding a dependency for something the stdlib or existing libraries already do.
- The project intentionally has no AI/LLM dependency; quick answers are local heuristics.
