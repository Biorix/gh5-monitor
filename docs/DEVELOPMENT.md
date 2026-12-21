# Development notes

## Build

Use JDK 17, Android SDK platform 34 and build-tools 34.0.0. The repository includes Gradle 8.7's wrapper. Configure `ANDROID_HOME` or an ignored `local.properties` containing `sdk.dir=...`.

```sh
./gradlew testDebugUnitTest :app:exportDebugApk
```

Use `./gradlew.bat` in PowerShell. The exported debug APK is `app/build/distributions/gh5-monitor-<versionName>.apk`. It installs as **GH5 Monitor English**. A normal `assembleRelease` produces an unsigned release build unless you configure your own signing. Do not commit keystores or passwords.

Use SemVer prerelease versions on `develop`. With `0.5.3` as the current public release, builds for the next patch start at `0.5.4-dev.1`, followed by `0.5.4-dev.2` and so on. The stable release is `0.5.4`. Increase Android's `versionCode` in `app/build.gradle.kts` for every new APK version. Rebuilding an existing version keeps its version and filename.

## Source map

| Path under `app/src/main/java/com/lumixmonitor` | Role |
| --- | --- |
| `ptp/` | PTP containers, bounded bulk reads and serialized USB transactions |
| `usb/` | Android USB discovery and permission handling |
| `lumix/LumixCamera.kt`, `LumixRemote.kt` | Camera operations and extended property groups |
| `lumix/LiveviewFrame.kt`, `LiveviewLoop.kt`, `LatestPresentation.kt` | Frame parsing, acquisition, decoding and latest-frame presentation |
| `RemoteCameraController.kt` | Extended settings, telemetry, camera files, MF / AF control |
| `MonitorViewModel.kt` | Connection lifecycle, app state and high-level commands |
| `monitor/` | OpenGL rendering, LUT parser, scopes, demo and preview recorder |
| `ui/` | Compose layouts, setting wheels, native assist navigator and menus |
| `PreviewDiagnosisController.kt` | Read-only camera-state capture, original JPEG / PNG / JSON and ZIP export |

Tests include parser fixtures and numerical helpers under `app/src/test`. Fixtures are bounded property/status replies, not image frames or complete device-information dumps.

## Protocol and transport

All PTP transactions share a fair lock. A request and its data / response complete before another command uses the channel. Interrupt events run separately with short read timeouts. Acquisition and decoding avoid an unbounded queue; stale frames can be dropped in favor of the latest frame.

The Android 13 freeze investigation found long pauses around frame-command writes while lock wait and UI delivery were short. Shortening interrupt read timeout removed the periodic stalls on the tested phone. The proposed JNI / GC interaction is an explanation of the observation, not a complete kernel or ART trace.

Use camera-provided property descriptors and validate data lengths before parsing. Unknown sentinels must remain unknown rather than becoming ISO, aperture or time values. The photo and movie setting namespaces use different operations; see [the protocol reference](lumix-protocol-reference.md).

Native MF Assist START must carry explicit coordinates. Do not restore the old FFFF-as-last-position assumption or rely on an immediate MOVE after START. The phone's remembered area is not a physical-camera readback.

## Debug helpers

`app/src/debug` contains an Android Canvas / GPU comparison activity. The activity requires Android's `DUMP` permission so developers can launch it through the ADB shell. The regular monitoring interface provides the USB live-view diagnostics and the camera-free demo.

## GitHub Actions

The build workflow runs JVM unit tests and exports the versioned debug APK. The GitHub artifact name appends the first seven characters of the built commit SHA to the APK filename without the extension. The workflow does not communicate with a physical camera and cannot establish USB stability, exposure accuracy or end-to-end latency. Its artifacts use an ephemeral CI debug key and are not a replacement for the separately checked release APK.

## Publication boundary

The project implements its own Kotlin transport and UI. Separately downloaded Panasonic SDK libraries, sample executables, headers and original manuals are not distributed here. No Panasonic binary is linked by Gradle. Preserve attribution when changing inherited MIT source. Add synthetic fixtures or narrowly scoped replies without device identifiers; do not commit raw debugging sessions.
