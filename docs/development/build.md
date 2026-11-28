# Build

The project uses the Gradle wrapper. On Windows, replace `./gradlew` with `gradlew.bat`.

## Common tasks

| Task | Result |
|---|---|
| `./gradlew build` | Compile everything, run tests, run Android lint |
| `./gradlew :shared:build` | Shared library only (Android + JVM) |
| `./gradlew :androidApp:assembleDebug` | Debug APK |
| `./gradlew :androidApp:assembleRelease` | Release APK |
| `./gradlew :androidApp:installDebug` | Debug APK installed on a connected device |
| `./gradlew :desktopApp:run` | Run the Desktop app |
| `./gradlew :desktopApp:hotRun --auto` | Compose hot reload |
| `./gradlew :relay:run` | Run the relay locally |
| `./gradlew :relay:installDist` | Relay distribution in `relay/build/install/relay` |

## Output locations

| Output | Path |
|---|---|
| Debug APK | `androidApp/build/outputs/apk/debug/androidApp-debug.apk` |
| Release APK | `androidApp/build/outputs/apk/release/` |
| Android lint report | `androidApp/build/reports/lint-results-debug.html` |
| Relay ZIP | `relay/build/distributions/` |
| Relay scripts | `relay/build/install/relay/bin/` |
| Desktop package | `desktopApp/build/compose/binaries/` |

## Desktop packaging

`desktopApp/build.gradle.kts` configures Compose Desktop distributions:

```kotlin
targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
packageName = "org.medali.pulseroom"
packageVersion = "1.0.0"
modules("java.prefs")
windows { iconFile.set(project.file("icons/icon.ico")) }
```

Useful tasks:

```bash
./gradlew :desktopApp:packageDistributionForCurrentOS
./gradlew :desktopApp:packageMsi      # Windows
./gradlew :desktopApp:packageDmg      # macOS
./gradlew :desktopApp:packageDeb      # Linux
```

Packaging requires the JDK's `jpackage` tooling. `java.prefs` is included explicitly because the
Desktop app stores settings with `java.util.prefs`.

## Relay distribution

```bash
./gradlew :relay:distZip
./gradlew :relay:distTar
```

The archive contains platform start scripts and all runtime dependencies. See
[relay deployment](../deployment/relay-deployment.md).

## Build configuration

`gradle.properties` enables:

```properties
org.gradle.configuration-cache=true
org.gradle.caching=true
org.gradle.jvmargs=-Xmx3072M -Dfile.encoding=UTF-8
kotlin.daemon.jvmargs=-Xmx3072M
```

Consequences:

- The first build is slower; later builds reuse the configuration cache.
- Changing build scripts or the version catalog invalidates the configuration cache.
- On Windows, an interrupted build can leave daemon locks behind. If you see
  `Timeout waiting to lock ...` or `Could not get file mode for ...`:

  ```bash
  ./gradlew --stop
  ```

  Then rerun. Deleting a module's `build/kotlin` directory also clears stale incremental caches.

## Version catalog

All dependency versions live in `gradle/libs.versions.toml`. Prefer adding libraries there and
referencing them as `libs.<alias>` rather than hard-coding coordinates in module build files.

## Android build notes

- `android.nonTransitiveRClass=true` and `android.useAndroidX=true` are set in `gradle.properties`.
- The shared module enables Android resources and Compose resources.
- `usesCleartextTraffic="true"` is set in the manifest so `ws://` LAN rooms work; online rooms use
  `wss://`.
