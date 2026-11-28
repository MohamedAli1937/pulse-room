# Known Issues

Last reviewed: 2026-11-28

This is a working list, not a contract. It records gaps that are known today so they are not forgotten and can be scheduled later. It is intentionally allowed to shrink.

## How to use this file

| Status | Meaning | When it is fixed |
|---|---|---|
| **Blocker** | Must be fixed before publishing to real users | Delete the entry |
| **Fix later** | Real defect or gap, but not urgent | Fix in a normal release, then delete the entry |
| **Scale** | Deliberately deferred; only matters when the app grows | Do it when you upscale, then delete the entry |
| **By design** | Accepted trade-off, not a bug | Keep as context; only change if the product decision changes |

**Can I delete entries later?** Yes. Delete a `Blocker` or `Fix later` entry as soon as it is fixed. Delete a `Scale` entry when it is done or no longer planned. Keep `By design` entries until the decision itself changes. Git history is the archive.

IDs are stable. A missing number means the entry was removed; do not renumber the remaining items.

Permanent decisions belong in [`decisions/`](../decisions/README.md), not here.

## 1. High priority

| ID | Status | Priority | Issue | Where | Next step |
|---|---|---|---|---|---|
| KI-001 | Fix later | High | Relay URL is compiled into the app | `engine/RelayProtocol.kt` (`DEFAULT_RELAY_URL`), `androidApp/.../MainActivity.kt`, `desktopApp/.../main.kt`, `engine/PulseClient.kt` | See details below |
| KI-002 | Blocker (when distributing) | High | Release signing is not configured for automated release builds | `androidApp/build.gradle.kts` (no `signingConfigs`) | Add a signing config or document manual signing before publishing |
| KI-003 | Fix later | Medium | Lesson writes are not atomic | `jvmMain/engine/FileLessonStorage.jvm.kt`, `androidMain/engine/FileLessonStorage.android.kt` (`write`) | Write to a temporary file in the same directory, then replace the original with a safe file-replacement operation that preserves the existing file if it fails |
| KI-004 | Fix later | Medium | Version numbers are duplicated and manual | `androidApp/build.gradle.kts` (`versionCode`, `versionName`), `desktopApp/build.gradle.kts` (`packageVersion`) | Single source for the version; bump `versionCode` per release |
| KI-005 | Fix later | Medium | Android backup policy is not explicitly defined for app data | `androidApp/src/main/AndroidManifest.xml` (`android:allowBackup="true"`) | Decide what data may be backed up; disable backup or configure explicit backup rules accordingly |

### KI-001 details: relay URL

- `DEFAULT_RELAY_URL` is a `const val`, so the literal is inlined into the Android and Desktop builds.
- **Android teacher:** no override. `MainActivity` calls `OnlineSession(DEFAULT_RELAY_URL)`.
- **Desktop teacher (hybrid):** `PULSE_RELAY_URL` environment variable at startup, otherwise the constant.
- **Student:** the `Advanced` field can override it per join; otherwise the constant.
- **QR / join link:** `LessonHost.joinLink()` and `JoinLink` carry the room code, LAN addresses, and port only. They do **not** carry the relay, so scanning a QR cannot move a student to a new relay.
- **If the relay moves:** the Android teacher loops on `Online: reconnecting (...)`. Students on old builds keep trying the old relay. Old APKs cannot be fixed remotely.
- **Possible fixes:**
  1. `BuildConfig` / `resValue` for build-time variants (small; still needs a release).
  2. Runtime "Relay server" setting on Android (rescues installed APKs).
  3. Put the relay in the join link / QR (best rendezvous; protocol change).
  4. Keep the old host as a proxy during migration (operational).
- **Suggested path:** 1 + 2 now; 3 + a fallback list when the relay is likely to move.

## 2. Normal fixes

| ID | Status | Priority | Issue | Where | Next step |
|---|---|---|---|---|---|
| KI-006 | Fix later | Low | Date/time ignores the locale | `jvmMain/engine/Platform.jvm.kt`, `androidMain/engine/Platform.android.kt` (`formatDate`, `formatTime`) | Use locale-aware formatting; part of the i18n work |
| KI-007 | Fix later | Low | Settings keys are raw strings duplicated in load/save | `ui/Theme.kt` (`loadSettings`, `saveSettings`) | Extract constants or a small enum |
| KI-009 | Fix later | Low | Android HTML export uses `cacheDir` | `androidApp/.../AndroidExtras.kt` (`exportHtml`) | Use `filesDir` so the OS cannot clear the file before printing |
| KI-010 | Fix later | Low | Android window theme stays light in dark mode | `androidApp/src/main/AndroidManifest.xml` (`Theme.Material.Light.NoActionBar`) | Use a DayNight/splash theme |
| KI-011 | Fix later | Low | Desktop export UX is inconsistent | `desktopApp/.../DesktopReportExporter.kt` | Markdown asks for a path; HTML auto-saves. Align them |
| KI-013 | Fix later | Medium | Relay per-IP limits can throttle a whole classroom behind one NAT, and depend on the proxy passing the real client IP | `relay/.../Main.kt`, `RateLimiter.kt` (`pickClientIp`) | Test behind the real proxy (including Tailscale Funnel) from two networks; check how student retries count against the 40 failed joins per minute; consider limits per IP and room code |

## 3. When upscaling

| ID | Status | Priority | Issue | Where | Next step |
|---|---|---|---|---|---|
| KI-020 | Scale | Medium | UI strings are inline English | `shared/.../ui/*.kt` | Add Compose resources / a string layer |
| KI-021 | Scale | Medium | Engine-generated text is English too | `engine/LessonHost.kt`, `Timeline.kt`, `Coach.kt`, `Stats.kt`, `Export.kt`, `RelayTransport.kt`, `Nicknames.kt`, `Demo.kt` | Localize reports, insights, status lines, nicknames |
| KI-022 | Scale | Medium | Rejection reasons are free text over the wire | `engine/Protocol.kt` (`ServerMessage.Rejected`), `engine/LessonHost.kt` | Send stable codes and map them to text on the client |
| KI-024 | Scale | Low | Ports and bind addresses are fixed by design | `engine/Protocol.kt`, `engine/RelayProtocol.kt`, `desktopApp/.../LocalKtorTransport.kt`, `relay/.../Main.kt` | Externalize only if a deployment or product requirement calls for configurable ports |
| KI-025 | Scale | Low | Storage locations and preference names are intentionally stable | `desktopApp/.../main.kt`, `androidApp/.../MainActivity.kt`, `AndroidExtras.kt`, `PrefsSettingsStore.kt` | Preserve existing locations; implement migration if a future change requires relocating them |
| KI-026 | Scale | Low | Lesson JSON has no schema version | `engine/LessonRepository.kt` (`LessonRecord`) | Add a version field before a breaking schema change |
| KI-027 | Scale | Low | Relay reconnect uses a fixed 2 s delay | `engine/RelayTransport.kt` (`delay(2_000)`) | Add exponential backoff if relay load grows |
| KI-030 | Scale | Low | No `pulse://join` deep link | `androidApp/src/main/AndroidManifest.xml` | Add an intent filter if links are shared outside the app |
| KI-031 | Scale | Low | No relay fallback list | `engine/RelayProtocol.kt`, `engine/PulseClient.kt` | Add a list of relays for migration safety |
| KI-032 | Scale | Low | The relay uses an unbounded outbound channel per socket | `relay/.../Main.kt` | Use a bounded channel and close or drop slow consumers |

## 4. Accepted trade-offs (not bugs)

These are deliberate. Keep them here as context; do not "fix" them without changing the product decision.

- **No student accounts.** The room code is the only access control.
- **Blocks are tied to a client ID, not to a person.** A blocked student can return with a fresh client ID (for example after clearing app data). Locking the room is the stronger control.
- **The relay is unauthenticated, in-memory, and single-instance.** It forwards opaque payloads and stores nothing. Restarting it drops rooms.
- **No per-student analytics and no AI.** Quick answers are deterministic heuristics.
- **LAN rooms use cleartext `ws://`.** Online rooms use `wss://`.
- **The Android teacher cannot host a LAN room.** Android teacher rooms always use the relay.
- **Demo data and the settings preview are hardcoded.** They are illustrative, not user data.
- **Brand/status colors are hardcoded in the theme.** They are brand values, not arbitrary UI colors.
- **UI text is English until i18n is decided.** See KI-020 to KI-022.
- **`android:usesCleartextTraffic="true"` is broad.** It is needed for `ws://` LAN rooms; a network security config cannot easily whitelist arbitrary private IPs.
- **Services bound to `0.0.0.0` listen on available network interfaces.** Reachability depends on network configuration and firewall rules. This bind behavior is intentional for LAN connectivity.
- **The "Sample button" in Settings is intentional.** It previews the current theme.

## Suggested order

1. KI-001 relay URL (biggest operational risk).
2. KI-003 atomic lesson writes (protects user data).
3. KI-002 + KI-004 release signing and versioning (before distributing).
4. KI-005 backup decision (privacy).
5. KI-020 to KI-022 i18n, if you need non-English classrooms.
6. Everything else when it matters.
