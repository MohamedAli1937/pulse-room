# Project Structure

```
pulse-room/
├── androidApp/                  Android application
│   └── src/main/
│       ├── kotlin/org/medali/pulseroom/
│       │   ├── MainActivity.kt          entry point, service wiring
│       │   ├── AndroidExtras.kt         settings, file export, keep-screen-on
│       │   └── AndroidQrScanner.kt      Google Code Scanner adapter
│       ├── res/
│       │   ├── mipmap-*/                launcher icons (legacy PNG + adaptive)
│       │   ├── values/strings.xml       app_name = "Pulse Room"
│       │   └── xml/file_paths.xml       FileProvider paths for exports
│       └── AndroidManifest.xml
│
├── desktopApp/                  Compose Desktop application
│   ├── icons/icon.ico           Windows installer icon
│   └── src/main/
│       ├── kotlin/org/medali/pulseroom/
│       │   ├── main.kt                  window, PlatformServices
│       │   ├── LocalKtorTransport.kt    embedded Ktor server + UDP discovery
│       │   ├── Network.kt               local IPv4 address ranking
│       │   ├── PrefsSettingsStore.kt    java.util.prefs settings
│       │   └── DesktopReportExporter.kt file chooser + save
│       └── resources/icon.png           window icon
│
├── relay/                       Relay server (JVM, Ktor CIO)
│   └── src/
│       ├── main/kotlin/org/medali/pulseroom/relay/
│       │   ├── Main.kt                  endpoints, rooms, forwarding, limits
│       │   └── RateLimiter.kt           sliding-window limiter, client IP parsing
│       └── test/kotlin/org/medali/pulseroom/relay/
│           └── RateLimiterTest.kt
│
├── shared/                      Kotlin Multiplatform library
│   └── src/
│       ├── commonMain/
│       │   ├── kotlin/engine/            protocol, room, stats, transports
│       │   ├── kotlin/org/medali/pulseroom/ui/   Compose UI
│       │   ├── composeResources/         logo vectors, Inter font files
│       ├── androidMain/kotlin/engine/    Android actuals (file, lock, date, discovery)
│       ├── jvmMain/kotlin/engine/        JVM actuals (same four files)
│       ├── commonTest/kotlin/engine/     unit tests
│       ├── androidHostTest/              Android host test source set
│       └── jvmTest/                      Desktop test source set
│
├── brand/                       Brand masters (icons, logos, banner, BRAND.md)
├── docs/                        This documentation + brand copies
├── gradle/libs.versions.toml    Version catalog
├── build.gradle.kts             Root plugin declarations
├── settings.gradle.kts          Module includes and repositories
└── gradle.properties            JVM args, caches, AndroidX flags
```

## Modules

`settings.gradle.kts` includes four Gradle projects:

| Gradle path | Plugin | Output |
|---|---|---|
| `:shared` | Kotlin Multiplatform + Android KMP library + Compose | `.aar` (Android) and `.jar` (JVM) |
| `:androidApp` | Android application + Compose compiler | APK / AAB |
| `:desktopApp` | Kotlin JVM + Compose Desktop | Run task, MSI/DMG/DEB |
| `:relay` | Kotlin JVM + `application` | Executable distribution |

## Shared source sets

| Source set | Contents |
|---|---|
| `commonMain` | All protocol, domain, and Compose UI code |
| `androidMain` | `actual` implementations for Android: file storage, locking, date/time, UDP discovery |
| `jvmMain` | The same `actual` implementations for the JVM |
| `commonTest` | Pure unit tests (run on both targets) |
| `androidHostTest` | Android host-test source set (currently no tests) |
| `jvmTest` | Desktop test source set (currently no tests) |

The four `actual` pairs in `androidMain` and `jvmMain` are byte-identical because both targets run on
a JVM. They are kept separate on purpose: the project does not use a shared intermediate source set,
so each target has its own copy.

## Naming conventions

- `engine` package: platform-independent logic. No Compose imports.
- `org.medali.pulseroom.ui`: Compose screens and reusable UI primitives.
- Platform packages (`org.medali.pulseroom` in `androidApp` / `desktopApp`): entry points and
  platform adapters only.

## Generated and ignored directories

- `**/build/` — Gradle output.
- `**/bin/` — IDE-compiled copies (IntelliJ), safe to delete and regenerate.
- `.gradle/`, `.kotlin/`, `.idea/`, `.vscode/` — tooling state.
- `local.properties` — machine-specific Android SDK path.
