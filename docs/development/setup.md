# Setup

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 17 or newer (21 recommended) | Gradle 9.5.1 and AGP 9.1.1 require a modern JDK |
| Android SDK | API 37 platform + build tools | Needed only for the Android module |
| Android Studio or IntelliJ IDEA | Current stable | Optional; the Gradle wrapper is enough |
| Git | Any recent version | — |

No API keys, accounts, or external services are required to build or run the project.

## Android SDK

Create `local.properties` in the repository root (it is git-ignored):

```properties
sdk.dir=C:\\Android\\Sdk
```

On macOS/Linux the path looks like `/Users/<name>/Library/Android/sdk`.

The Android app uses:

- `compileSdk = 37`
- `minSdk = 24`
- `targetSdk = 37`

## First build

```bash
./gradlew build
```

This compiles all modules, runs unit tests, and runs Android lint. On Windows use
`gradlew.bat build`.

If Gradle reports a missing SDK, confirm `local.properties` and install the requested platform in
SDK Manager.

## Running the apps

Desktop (teacher):

```bash
./gradlew :desktopApp:run
```

Android (teacher or student):

```bash
./gradlew :androidApp:installDebug
```

or open the project in Android Studio and run the `androidApp` configuration.

Relay (only needed for online rooms you host yourself):

```bash
./gradlew :relay:run
```

## Configuration

### Relay URL

The default public relay is defined in `shared/src/commonMain/kotlin/engine/RelayProtocol.kt`:

```kotlin
const val DEFAULT_RELAY_URL = "wss://pulse-relay.tail3e79c9.ts.net"
```

- Android teacher rooms and online student joins use this value.
- The Desktop app can override it for hybrid rooms with the `PULSE_RELAY_URL` environment variable.
- Students can also type a relay address under **Advanced** on the join screen.

### Local settings

- Desktop: `java.util.prefs` node `pulse-room`.
- Android: `SharedPreferences` file `pulse_room`.

Settings store the theme mode, accent, text size, and the color-blind palette flag.

### Lesson storage

- Desktop: `~/.pulse-room/lessons/*.json`.
- Android: the app's internal `files/lessons` directory.

## Common setup issues

| Symptom | Fix |
|---|---|
| `SDK location not found` | Add `sdk.dir` to `local.properties` |
| `Unsupported class file major version` | Run Gradle with JDK 17+ |
| Android device cannot reach a local room | Same Wi-Fi, firewall allows the host port, AP isolation disabled |
| Relay unreachable | Check the URL, TLS certificate, and `/health` endpoint |
