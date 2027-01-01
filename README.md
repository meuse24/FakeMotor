# M24 FakeMotor

[Deutsch · vollständiges Handbuch](README.de.md) · [Listen to the engines](https://meuse24.github.io/FakeMotor/en.html#sound) · [Watch the trailer](https://meuse24.github.io/FakeMotor/media/en.mp4) · [FAQ](https://meuse24.github.io/FakeMotor/en.html#faq)

[![M24 FakeMotor — seven engines, one phone. Sprint cockpit with starting lights.](site/media/social.jpg)](https://meuse24.github.io/FakeMotor/en.html)

[![Latest release](https://img.shields.io/github/v/release/meuse24/FakeMotor?color=b4df32)](https://github.com/meuse24/FakeMotor/releases/latest)
[![APK downloads across releases](https://img.shields.io/github/downloads/meuse24/FakeMotor/total?label=release%20downloads)](https://github.com/meuse24/FakeMotor/releases)
![Android 8.0 and up](https://img.shields.io/badge/Android-8.0%2B-3ddc84)
[![MIT code license](https://img.shields.io/badge/code-MIT-blue)](LICENSE)

FakeMotor synthesizes engine sounds on your Android phone as you drive. Try a V8 in an EV, tune a motorcycle engine, or hear what a starship sounds like at idle. All seven engines work in the simulator without a car, location access or an OBD2 adapter.

**[Download the signed APK](https://github.com/meuse24/FakeMotor/releases/latest)** · [Quick guide](https://meuse24.github.io/FakeMotor/en.html#info) · [Report a bug](https://github.com/meuse24/FakeMotor/issues/new/choose)

## Try a sprint

<img align="right" width="210" src="docs/sprint-demo.gif" alt="Recorded simulator run showing the five starting lights, tachometer, gear changes and elapsed time">

1. Open **Sprint** from the top-right menu. Tap the target speed to change it.
2. Start the engine. Hold the gas pedal on the right, then tap **Start lights**.
3. When all five lights go out, tap **+** on the left. Your reaction time counts.
4. Shift before the rev limiter kicks in. Compare your splits with your best run.

Prefer to experiment? In the workshop, compare a stock engine with your own tune. Adjust ten sound controls, then use the dyno to hear how the engine responds to load at a fixed RPM.

**Before 1.0**, feedback on pedal reach, audio delay and small displays is especially useful. [Tell us what you tried](https://github.com/meuse24/FakeMotor/discussions) in English or German. Include the device, Android version and audio output. Keep routes and identifiers private.

<br clear="right">

## Drive with Live

Mount the phone securely and configure the app while parked. Enable precise location for **Live**. GPS provides speed, while the accelerometer and gyroscope help the engine respond between GPS updates. A compatible Bluetooth Classic or BLE OBD2 adapter can supply speed and pedal data. Vehicle support varies.

Android Auto exposes media controls for selecting and stopping engines. Sideloaded builds need additional setup. See the [Android Auto guide](https://meuse24.github.io/FakeMotor/en.html#android-auto). Only passengers should operate the app on the road. Keep warning sounds audible.

Trip recording is off by default. With location permission, the app requests outdoor temperature from Open-Meteo using rounded coordinates at engine start, including in the simulator. [Privacy in English and German](PRIVACY.md)

## Install and update

Open the APK from [Releases](https://github.com/meuse24/FakeMotor/releases/latest) on Android 8.0 or later. Compare its SHA-256 with the release notes. If prompted, allow installs from the app opening the file. You can revoke this afterwards.

For [Obtainium](https://github.com/ImranR98/Obtainium), add `https://github.com/meuse24/FakeMotor` as a GitHub source and select the release APK. Keep using the same signing source for updates. Back up trips before switching builds. Uninstalling clears local data.

## Development build 0.9.9 (20)

The cockpit now uses a more visible carbon weave around solid instrument faces and matching control backgrounds. A new personal best dims the cockpit for the fireworks and shows your time. The results screen keeps **OK** visible while you scroll through the chart and shifts.

The audio engine selects the output and fills the buffer before playback. See the [A53 measurements](docs/performance-0.9.9-a53.md), [device tests](docs/testbericht-0.9.9-a53.md) and [architecture notes](docs/refactoring-0.9.9.md) in German.

## Build and contribute

Open the project in Android Studio with Android SDK 37.1 installed. Use the Gradle wrapper from the project root. On Windows, use `.\gradlew.bat` instead of `./gradlew`.

```sh
./gradlew :core:test
./gradlew :app:assembleDebug
```

The [Kotlin core](core/src/main/kotlin/info/meuse24/fakemotor/core) models the drivetrain and synthesizes audio. The [Android app](app/src/main/java/info/meuse24/fakemotor) handles Compose, Canvas, sensors and AudioTrack. Debug and release signatures differ.

[Contributing](CONTRIBUTING.md) · [German technical notes on synthesis](docs/motorklang.md) · [OBD2 protocol and troubleshooting](docs/obd2.md) · [Sprint timing](docs/sprint.md)

## Credits and licensing

Created by Günther Meusburger (MEUSE24) with Claude Code and Codex. The code is [MIT licensed](LICENSE). The Suno-generated theme and sprint songs in both languages, including their use in promotional videos, are excluded from that license. Weather data by [Open-Meteo](https://open-meteo.com/) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
