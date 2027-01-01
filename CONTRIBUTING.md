# Testing and contributing to FakeMotor

English and German are both welcome. Deutsch ist genauso willkommen.

Use [Discussions](https://github.com/meuse24/FakeMotor/discussions) for questions, tuning ideas and device feedback. For a reproducible problem, [open an issue](https://github.com/meuse24/FakeMotor/issues/new/choose). Search existing reports first.

## A five-minute test before 1.0

1. While parked, run the simulator with the phone speaker. Try holding the gas and shifting with your other thumb. Can you reach 100% without leaving the pedal?
2. Repeat in landscape. Note any clipped controls, especially with larger text or display scaling.
3. Start a sprint and watch the lights. Does the first shift register? Repeat over Bluetooth if available and describe any change in audio delay.

Include the app version, device, Android version, mode and output. **Reports are public.** Do not attach full trip exports, GPS tracks, VINs, addresses, Bluetooth IDs, keys or unreviewed logs. Never operate the phone while driving.

## First contributions

- Check English and German wording against the app on a small screen. Suggest a shorter label with a cropped simulator screenshot.
- Add a small regression test for a reproducible issue in [core](core/src/test/kotlin/info/meuse24/fakemotor/core).
- Improve the [German guide](README.de.md) or an English example. For website translations, edit the corresponding `data-en` value in `site/index.html`, run `python tools/site_en.py` with Python 3.10+ and commit both pages.

## Pull requests

Keep changes focused. Explain how to reproduce the original behavior and how you tested your change. Run `./gradlew :core:test :app:assembleDebug` (Windows PowerShell: `.\gradlew.bat :core:test :app:assembleDebug`). For UI changes check both orientations and languages. Never commit signing material, local paths, drive recordings or generated video bundles.
