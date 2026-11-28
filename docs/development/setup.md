# Setup & Build

On Windows, replace `./gradlew` with `gradlew.bat`.

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 17 or newer (21 recommended) | Gradle 9.5.1 and AGP 9.1.1 require a modern JDK |
| Android SDK | API 37 platform + build tools | Needed only for `:androidApp` (`minSdk 24`, `compileSdk 37`, `targetSdk 37`) |
| Android Studio or IntelliJ IDEA | Current stable | Optional; the Gradle wrapper is enough |
| Git | Any recent version | — |

No API keys, accounts, or external services are required to build or run the project.

## Android SDK

Create `local.properties` in the repository root (it is git-ignored):

```properties
sdk.dir=C:\\Android\\Sdk   # macOS/Linux: /Users/<name>/Library/Android/sdk
```

## Common Gradle tasks

| Task | Result |
|---|---|
| `./gradlew build` | Compile everything, run unit tests, and run Android lint |
| `./gradlew :shared:build` | Shared library only (Android + JVM) |
| `./gradlew :desktopApp:run` | Run the Desktop app (`:desktopApp:hotRun --auto` for hot reload) |
| `./gradlew :desktopApp:packageDistributionForCurrentOS` | Package MSI / EXE / DMG / DEB under `desktopApp/build/compose/binaries/` |
| `./gradlew :desktopApp:packageMsi` / `:desktopApp:packageExe` | Windows MSI / EXE installer (`Pulse Room-1.0.0.msi` / `.exe`, requires WiX) |
| `./gradlew :androidApp:assembleDebug` | Debug APK (`androidApp/build/outputs/apk/debug/Pulse Room-debug.apk`) |
| `./gradlew :androidApp:assembleRelease` | Release APK (`androidApp/build/outputs/apk/release/`) |
| `./gradlew :androidApp:installDebug` | Install debug APK on a connected device |
| `./gradlew :relay:run` | Run the relay locally |
| `./gradlew :relay:distZip` | Package relay ZIP under `relay/build/distributions/` |
| `./gradlew :relay:installDist` | Relay distribution under `relay/build/install/relay/bin/` |

Desktop packaging requires JDK `jpackage` (`java.prefs` is included in `desktopApp/build.gradle.kts`
because settings use `java.util.prefs`). For relay production setup, see
[relay](../deployment/relay.md).

## Configuration

### Relay URL

The default public relay is defined in `shared/src/commonMain/kotlin/engine/RelayProtocol.kt`:

```kotlin
const val DEFAULT_RELAY_URL = "wss://pulse-relay.tail3e79c9.ts.net"
```

- Android teacher rooms and online student joins use this value.
- The Desktop app can override it for hybrid rooms with `PULSE_RELAY_URL`.
- Students can override it per join under **Advanced** on the join screen.

### Local settings & lesson storage

- **Settings:** `java.util.prefs` node `pulse-room` on Desktop; `SharedPreferences` file `pulse_room` on Android.
- **Lessons:** `~/.pulse-room/lessons/*.json` on Desktop; internal `files/lessons` directory on Android.

## Build configuration & troubleshooting

`gradle.properties` enables configuration cache, build cache, `android.nonTransitiveRClass=true`,
`android.useAndroidX=true`, and `-Xmx3072M`. All dependency versions live in `gradle/libs.versions.toml`.

| Symptom | Fix |
|---|---|
| `SDK location not found` | Add `sdk.dir` to `local.properties` |
| `Unsupported class file major version` | Run Gradle with JDK 17+ |
| Windows daemon lock (`Timeout waiting to lock ...`) | Run `./gradlew --stop` and rerun (or clear `build/kotlin`) |
| Android device cannot reach a local room | Same Wi-Fi, firewall allows host port, AP isolation off (see [networking](../deployment/networking.md)) |
| Relay unreachable | Check URL, TLS certificate, and `/health` |
