# Dochai AI

An offline-first, privacy-first Android task assistant. It understands everyday commands with a deterministic
rule engine (no generative AI), keeps everything on the device, and has **no internet permission**.

**Status: Phase 1 — Offline Foundation.** See [docs/MILESTONE_PHASE1.md](docs/MILESTONE_PHASE1.md) for exactly what is
implemented, what was verified, and what was not.

## What it does today

| Area | Phase 1 |
|---|---|
| Commands | greeting, how are you, thanks, help, show commands, time, date (relative and weekday phrases), battery, open an app, open Dochai's own settings, repeat, clear chat, cancel/yes/no, and an honest "that needs the internet" reply (weather, news, search, traffic, world time, sports, stocks) |
| Screens | Assistant, History (search, delete, retention), Commands, Settings, About, Diagnostics |
| Privacy | no `INTERNET` permission (build-enforced), no analytics, no accounts, backups excluded, local error log only |
| Theme | Dochai dark and light themes, optional wallpaper colors on Android 12+ |
| Language | English. Locale data files are separate from code so other languages (including Mara) can be added without engine changes |

Voice, notifications, alarms, calls, messages and setup downloads are **not** in this build. They are labeled
"Coming later" in the app and are not clickable.

## Requirements

- JDK 21 (the Gradle toolchain is pinned to 21; Gradle downloads it automatically if it can)
- Android SDK with **Platform 37.1** (`platforms;android-37.1`) and **Build-Tools 37.0.0**
- Internet access for the first Gradle sync (Google Maven and Maven Central). Dochai itself never uses the network.

Point Gradle at the SDK with either `ANDROID_HOME`/`ANDROID_SDK_ROOT` or a `local.properties` file (not committed):

```properties
sdk.dir=/path/to/Android/sdk
```

Install the SDK pieces from the command line if you do not use Android Studio:

```bash
sdkmanager "platforms;android-37.1" "build-tools;37.0.0" "platform-tools"
```

## Build and run

```bash
# Debug APK  ->  app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebug

# Install on a connected device or emulator (Android 8.0 / API 26 or newer)
./gradlew :app:installDebug

# Release bundle (unsigned)  ->  app/build/outputs/bundle/release/app-release.aab
./gradlew :app:bundleRelease

# Everything that must pass before merging: unit + UI tests, lint, network-isolation and manifest-permission guards
./gradlew check
```

The debug build installs as `com.dochai.ai.debug`, so it can sit beside a release build.

Open the project in Android Studio (a version that supports AGP 9.5) with *File ▸ Open* on this folder.

### Signing a release

The release bundle is produced **unsigned**; no keystore is in the repository and none is ever committed
(`*.jks`, `*.keystore`, `keystore.properties` are ignored). Sign it with your own key, for example in Android Studio
(*Build ▸ Generate Signed App Bundle*) or with `jarsigner`/`apksigner` plus `bundletool`.

## Tests

```bash
./gradlew :core:domain:test        # command engine, grammar, utterance corpus (JVM, fast)
./gradlew testDebugUnitTest        # all unit tests, including Compose UI and Room tests via Robolectric
```

Behind a throttled proxy, Maven Central may refuse the 165 MB Robolectric native runtime. The tests do not need it, so add
`-Pdochai.excludeRobolectricNative=true`. See [docs/TESTING.md](docs/TESTING.md) for what each suite covers.

## Repository map

```
app/                    Application, MainActivity, navigation, Hilt engine wiring, manifest, backup rules
core/domain/            Pure Kotlin: command engine, grammar, ports, data files (registry.json, locales/en.json)
core/data/              Android adapters: Room history, DataStore settings, battery/apps/launcher, error log
core/designsystem/      Theme, fonts, tokens and reusable Compose components
core/testing/           Fakes, in-memory repositories, the utterance corpus
feature/assistant/      Assistant, History and Commands screens and ViewModels
feature/settings/       Settings, About and Diagnostics
build-logic/            Convention plugins and the two build guards
config/                 permissions-allowlist.txt (the manifest guard reads this)
docs/                   Architecture decisions, privacy, permissions, testing, milestone report
```

Start with [ARCHITECTURE.md](ARCHITECTURE.md).

## Privacy in one paragraph

Dochai reads the time, date and battery from Android, and launches apps through the launcher intent. Conversations are stored in
an on-device database you can search, export or delete. The merged manifest declares no permissions; a Gradle guard fails the
build if one that is not on `config/permissions-allowlist.txt` appears, and a second guard fails it if networking APIs show up
in source. Details: [docs/PRIVACY.md](docs/PRIVACY.md), [docs/PERMISSIONS.md](docs/PERMISSIONS.md).

## Licenses

Dochai's own license is not set yet (decision for the project owner). Bundled fonts are under the SIL Open Font License; see
[THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) and the `licenses/` folder.
