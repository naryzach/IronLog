# Wear OS store screenshots

Makes the screenshots in `store/screenshots/wear/` from a Wear OS emulator, using invented workout data (a "Push Day" with Bench Press, Pull Up, Plank).

```
# 1. boot a Wear OS emulator (any round or square one); note its adb serial, e.g. emulator-5560
# 2. from the project root
powershell -NoProfile -ExecutionPolicy Bypass -File tools\wear-screenshots\make-screenshots.ps1 -Serial emulator-5560
```

Add `-SkipBuild` to reuse the last build and `-OutDir somewhere` to write elsewhere (the default overwrites `store/screenshots/wear/`).

## How it works

- `screenshots.init.gradle` is a Gradle init script. It adds `HarnessReceiver.kt` and `AndroidManifest.xml` from this folder to the watch **debug** variant only. Nothing in the project's own files changes, and release builds never contain it.
- `HarnessReceiver` stands in for the phone: when it gets `adb shell am broadcast ... --es kind bench` it puts the same Data Layer item that `WearSyncManager` publishes, filled with mock data. Kinds: `bench`, `rest` (`--ei sec N`), `ohp`, `squat`, `pullup`, `plank`, `done`, `idle`, and `full` (superset, long name and note: for checking the layout, not for the store), `steps`, `plank-steps` and `timing` (the step-size label, and a timed set with its stopwatch running: also layout checks).
- `make-screenshots.ps1` restarts the app for each shot, injects a heart rate with `adb emu sensor set heart-rate N`, pins the emulator clock to 10:09 so every frame shows the same time, and saves a 24-bit PNG (Play rejects an alpha channel). It finishes by checking that every file is square, at least 384 px and color type 2 (RGB).

## Look at every frame before you upload

Play needs the real interface only: no device frame, no added text or background, no transparency. The script can't judge the picture, so open each image. These are the mistakes this set had and how they were avoided:

- **Heart-rate chip on the weight/reps screens.** It pushes the Done button off the bottom of the round screen and clips the reps stepper. Those shots are taken without a heart rate (the chip shows on the rest, timed and idle shots; on the all-done screen the bottom edge cuts it in half).
- **Scrolled frames.** The clock is drawn over whatever scrolls under it, so text is overprinted. Don't add scrolled frames.
- **Scaled emulator display.** `wm size` / `wm density` at 2x leaves black blocks over the text in the headless emulator. Use the native size (454 x 454 is above Play's 384 minimum).
- **Frames taken too early.** The headless emulator renders a few seconds behind; the script waits before each capture.
- **Rest ring crossing the clock.** The rest screen no longer draws the clock for this reason.
- **The heart-rate sensor only reports changes**, so each shot injects a value different from the previous one.

When a screen in `wear/src/main/java/.../ui/` changes, rerun the script and compare the frames with the old ones.
