# IronLog

An Android workout tracker: build workouts, log weight and reps, see how to load the bar, and keep your data safe on a cloud service or your NAS.

Kotlin, Jetpack Compose (Material 3), Room, DataStore, WorkManager, OkHttp. No account, no ads, no analytics: everything lives on your phone unless you set up a backup.

<p>
  <img src="docs/play-store/screenshots/1-today.png" alt="Today tab" width="200">
  <img src="docs/play-store/screenshots/2-workout.png" alt="Logging a workout" width="200">
  <img src="docs/play-store/screenshots/3-exercise-demo.png" alt="Exercise demo" width="200">
  <img src="docs/play-store/screenshots/4-exercise-history.png" alt="Exercise history" width="200">
  <img src="docs/play-store/screenshots/5-history.png" alt="Workout history" width="200">
  <img src="docs/play-store/screenshots/6-stats.png" alt="Stats" width="200">
</p>

## Features

| Feature | What it does |
|---|---|
| **Exercise library** | About 900 built-in exercises: 70 hand-written ones with step-by-step instructions and tips, plus ~830 more from the open free-exercise-db dataset (muscles, equipment, instructions; see Credits). Every name follows one convention: the movement on top and the equipment on the line underneath ("Leg Press" / Machine), whether it came from Strong ("Leg Press (Machine)") or the library ("Machine Leg Press"); the stored name is never touched. Search by any words of the name, equipment or muscle, filter by muscle or equipment, create your own, star favorites, hide ones you never use. Your own and imported exercises are kept and enriched when they match a library entry. |
| **Cartoon demos** | About 95% of the non-timed exercises have a looping cartoon animation, drawn from 113 movement patterns (squats, presses, rows, curls, olympic lifts, kettlebell work, core, plyometrics, 15 stretches...). Each is picked by an ordered set of name/equipment/muscle rules (`AnimationMatcher`), so a "Lat Pushdown" gets the cable pushdown and an "Incline Dumbbell Curl" gets the curl. 57 of them also have a **front view**: flip between Side and Front above the animation. Lying and bench movements (bench press, crunches, floor work) are side-view only, and foam rolling, cardio machines and a few odd gadgets have no demo. Attach your own GIF, image or video to any exercise (copied into the app and included in backups), or paste a link. |
| **Muscle maps** | Front and back cartoon body charts highlight primary (red) and secondary (amber) muscles. The Stats tab reuses the chart as a training-load heat map. |
| **Build workouts** | Routines or an empty workout you fill in as you go. Each routine exercise is **Simple** (sets, a rep range, rest; warm-ups and drop sets are copied from last time) or **Detailed** (every set spelled out: how many warm-ups, any set's type, optional weights and reps, where an empty box means "use last time"); a Simple/Detailed switch on each exercise flips between them without losing the detail. Adding an exercise: tap it in the picker (each row shows a small picture of the movement so you can tell versions apart) and it is added at once; press and hold to pick several, and two or more become a **superset** (done back to back, one rest after each round; link or unlink exercises later from the exercise menu; routines can hold supersets too, with a bar and a "Superset with next" button in the routine editor, and a workout started from the routine keeps them; every superset has a color of its own, in turn, so two back to back never match, shown in the workout, focus mode, the routine editor, a finished workout and the history list), with a **1RM calculator** right below **Add exercise**. Sets start empty with last time's matching warm-up or working weight and reps shown faintly as placeholders: type over them, or tick the set to take them as they are. Tap last time's numbers in the Previous column (or in focus mode) to copy them into the set for real. A new workout remembers the shape of last time: warm-up, drop and failure sets come back marked W, D and F. Swipe a set to the left to delete it (with Undo). The bar-load button appears only while you type the weight, and an RPE picker (6 to 10) only while you type the reps. An exercise note lives in its card (menu > Add note) and shows in the summary. The duration / volume / sets tiles stay pinned to the top as you scroll; long press them to pin or unpin. Optional settings: take "previous" from the last time you did the *same workout* (same routine or name, like Chest day), and share one **timeframe** across all exercises. Reorder and remove exercises mid-workout, warm-up / drop / failure sets, notes, smooth rest timer with vibration. |
| **Preset programs** | Opt-in built-in strength programs under **More > Preset programs** (disabled by default so your routine list stays clean): **Starting Strength**, **GZCLP**, **Texas Method** (Monday `5x5` at `90%` of last Friday, Wednesday `80%` recovery, Friday `+5 lb` / `+10 lb` intensity), and five **5/3/1** templates (**Classic with AMRAPs**, **Boring But Big**, **For Beginners**, **5s PRO + FSL**, and **1000% Awesome**). Configure your Training Maxes (or auto-estimate `90%` of best e1RM from history) and cycle week; IronLog computes warm-ups and working sets rounded to your gym's barbell and plates whenever you start a program workout. |
| **Load the bar** | Tap the scale icon next to a weight: a diagram shows exactly which plates go on each end of the barbell (or plate-loaded dumbbell), using only plates you own. Step to the next loadable weight with +/-. Configure bar weights and plate inventory in Settings (kg and lb kept separately), and tap a plate's color dot to match the plates in your gym. |
| **History** | The History tab lists every finished workout back to the beginning, with no filters. Each card is a full summary (duration, sets, volume, and every exercise with its number of sets) or, with the toggle in the top bar, a compact card that names the first few exercises. An exercise's own History tab (open the exercise from Exercises or Stats) has the timeframe filter (7 days ... 1 year, this year, or your own date range; optionally synced across all exercises via Settings) applied to its tiles, chart, rep records and sessions, with the year on every date. **Sessions** there opens every time you did it: the workout, the date, each set's weight and reps with its estimated 1RM, and the same timeframe. |
| **Analytics** | Workouts and volume per week, streaks, configurable estimated 1RM formulas and top-weight progress per exercise, rep records, live PR badges while you train, classic muscle balance heat map by default, and opt-in **weekly MEV / MAV / MRV volume landmarks** (**More > Stats & volume tracking**) across all 19 muscle groups with a toggle between **Direct + 0.5x secondary** and **Direct sets only** (`This week` or `7/30/90` day weekly averages). |
| **Import / export** | Full backup `.zip` (data + your media), JSON, and a per-set CSV. Imports JSON, zip and CSV, including other apps' CSVs (comma or semicolon separated; column names auto-detected and exercise names fuzzy-matched, preserving warm-up, drop and failure sets). Tested with a real Strong export: 703 workouts / 9,119 sets (2017-2026) imported with nothing skipped. Also supports standalone **Routine JSON** import (file or **Paste routine JSON** + **Copy AI screenshot-to-routine prompt** in Settings; see [Importing routines](#importing-routines)). Exercises that aren't in the library get muscles and a demo animation guessed from their name (stretching exercises keep the figure without lighting muscle highlights). Set notes and cardio distance are kept as exercise notes. |
| **Layout** | Clean look (white or near-black surfaces, hairline-outlined cards, blue accent) in light and dark. Tabs: Today, History, a raised center Start button, Stats, More (Exercises, equipment, import/export, backup, appearance live under More). Today shows your next routine, a week strip of days trained, quick stats, routines and recent workouts. The exercise page has Demo / Muscles / History tabs. Opening a past workout shows a read-only summary (date and time, duration, volume, records, muscles worked, every set); the Edit button brings back the editable table, Done returns to the summary. |
| **Notification** | While a workout is going, an ongoing notification stays up: tap it to get back to the workout, or use **Complete set** to log the next set (taking last time's numbers) without opening the app. With the rest option on it counts down your rest and offers Skip rest. Both are switches under More. |
| **Focus mode** | Flip the target icon in a workout (or turn it on in More): logs one set at a time with big steppers and a Done button, then a full-screen rest countdown, and the next set is ready when it ends. Tap a number to type an exact value; a small step label (like `±5`) moves the +/- buttons to a finer step, and the sizes are set in Settings > Workout & logging. Timed sets get a stopwatch (on the phone, in the notification and on the watch). Supersets alternate between their exercises. The compact table stays the default. |
| **Colors** | Settings > Appearance & colors: light / dark / system, Warm / Neutral / Pure (OLED black) backgrounds, and your own accent, secondary and muscle-highlight colors (presets or any hex). The whole app re-themes live. |
| **Backup** | To a folder via the system picker (Google Drive, Dropbox, OneDrive, Nextcloud, local), or to any WebDAV server (Synology, QNAP, TrueNAS, Unraid, OpenMediaVault, Nextcloud). Manual, after every workout, daily or weekly (WorkManager, optionally Wi-Fi only), keep-last-N pruning, one-tap restore. |
| **Wear OS watch** | An optional watch app (the `:wear` module, same application id as the phone app so Play can ship them together). While a workout is running it shows the next set with weight and rep steppers and a Done button, then a rest countdown with -15 / +15 / skip that buzzes when the rest ends, plus your live heart rate while the app is on screen, which the phone's workout screen shows too and never saves (the watch asks for the heart-rate permission the first time). The phone stays the one place the workout is stored; the watch mirrors it and sends taps back. The screen stays on only while a workout is in progress. |

## Build and run

Needs the Android SDK (platform 36) and JDK 17 or newer; the repo includes the Gradle wrapper (Gradle 9.6, Android Gradle Plugin 9.4, Kotlin 2.2). The application id is `com.naryzach.ironlog`.

On Linux or macOS use `sh ./gradlew` in place of `gradlew.bat`.

```
gradlew.bat :app:assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
gradlew.bat :app:testDebugUnitTest    # 253 unit tests
gradlew.bat :app:installDebug         # install on a connected device / emulator
gradlew.bat :wear:installDebug        # install the watch app on a connected Wear OS watch / emulator
gradlew.bat :wear:testDebugUnitTest   # 9 watch tests (guards that the two WearProtocol.kt copies match)
gradlew.bat :app:assembleRelease      # shrunk (R8) release APK
gradlew.bat :app:bundleRelease        # Play Store app bundle (.aab)
```

Release builds are signed with the Play upload key described by `keystore.properties` (copy `keystore.properties.example`; the key and that file are git-ignored, never commit them). Without it the release build is produced unsigned, so a missing key can't silently ship with the wrong one. The debug APK is signed with the local debug key.

## Publishing

`store/` holds everything for a Play Store listing: `listing.md` (title and descriptions), `PRIVACY.md` (privacy policy text), `RELEASE.md` (step-by-step closed-testing checklist, declarations and answers), `graphics/` (icon and feature graphic) and `screenshots/` (made from invented demo data; the same phone set is in `docs/play-store/screenshots/`, which this page uses; `screenshots/wear/` holds the watch ones, which `tools/wear-screenshots/` regenerates from a Wear OS emulator).

## Setting up backup

**Google Drive / Dropbox / OneDrive / Nextcloud:** Settings > Backup > *Cloud service or folder* > Choose folder, and pick a folder from that provider in the system picker. IronLog never sees your cloud password; it only gets access to the folder you chose.

**NAS:** enable WebDAV on the NAS (Synology: *WebDAV Server* package; QNAP: *WebDAV*; Nextcloud: `https://host/remote.php/dav/files/USER/`), then Settings > Backup > *NAS / WebDAV server*, enter the address, user and password, and press *Test connection & save*. The password is stored encrypted with a key in the Android Keystore and is excluded from Android's own backups. For a self-signed HTTPS certificate the app shows you the certificate fingerprint and lets you trust that one certificate; it never switches certificate checking off. Plain `http://` works on a home network (the app warns you).

A backup you start by hand goes on when you leave the app or the screen goes off. It runs as a job of its own, because Android closes an app's connections a few seconds after that. On a NAS a backup is called `.<name>.tmp` until all of it has arrived, so one that broke off never shows up as a backup; the next good backup clears it away.

SMB-only NAS: any file-manager app that mounts SMB shares as a storage provider (e.g. Solid Explorer, CX File Explorer) appears in the folder picker, so you can still back up to the share.

## Importing routines

Strong CSV exports include past logged workouts only and omit saved routine templates. IronLog lets you import standalone routines from a `.json` file (`More > Import & export > Choose a file to import`) or directly from text (**Paste routine JSON**). You can also tap **Copy AI screenshot-to-routine prompt** to copy a ready-made schema/prompt for turning routine screenshots into valid IronLog JSON with Claude or another LLM.

### Supported JSON shapes

`RoutineImporter` accepts any of the following (including text wrapped in ` ```json ... ``` ` markdown fences):

- A wrapper object with an optional top-level `"unit"` (`"lb"` or `"kg"`): `{ "unit": "lb", "routines": [ ... ] }`
- A JSON array of routine objects: `[ { "name": "Push Day", "exercises": [ ... ] }, ... ]`
- A single routine object: `{ "name": "Push Day", "exercises": [ ... ] }`
- A full IronLog export/backup JSON (`"format": "ironlog"`).

### Schema example

```json
{
  "unit": "lb",
  "routines": [
    {
      "name": "Push Day",
      "notes": "Optional routine notes",
      "exercises": [
        {
          "name": "Bench Press (Barbell)",
          "restSeconds": 150,
          "notes": "Pause on chest",
          "sets": [
            { "type": "WARMUP", "weight": 95, "reps": 8 },
            { "type": "NORMAL", "weight": 185, "reps": 5 },
            { "type": "DROP", "weight": 135, "reps": 10 },
            { "type": "FAILURE", "weight": 115, "reps": 12 }
          ]
        },
        {
          "name": "Lateral Raise (Dumbbell)",
          "sets": 3,
          "repsMin": 12,
          "repsMax": 15,
          "restSeconds": 60
        }
      ]
    }
  ]
}
```

### Field rules and defaults

- **Exercises**: specify `"exerciseId"` or `"name"` / `"exerciseName"` / `"exercise"`. Names are fuzzy-matched against IronLog's built-in library (`Bench Press (Barbell)` -> `Barbell Bench Press`); unmatched names automatically create custom exercises. `"items"` is accepted as an alias for `"exercises"`.
- **Units & weights**: `"unit"` (`"lb"` or `"kg"`) can be set at the file, routine, exercise, or set level, falling back to the unit selected in the import dialog. Each set also accepts explicit `"weightKg"` or `"weightLb"` fields. Use `0` (or omit `"weight"`) for bodyweight or "use last time" sets.
- **Set types**: `"type"` (or `"setType"` / `"kind"`) accepts `NORMAL` (`N`, `WORKING`), `WARMUP` (`W`), `DROP` (`D`, `DROPSET`), and `FAILURE` (`F`, `FAIL`, `AMRAP`).
- **Simple vs. detailed**: passing an explicit `"sets"` array creates a Detailed routine (`setPlan` encoded), while also deriving `targetSets`, `repsMin`, and `repsMax` from working sets. Passing `"sets": 3` with `"reps": "8-12"` (or `"repsMin"` / `"repsMax"`) creates a Simple routine.
- **Deduplication**: re-importing a routine matches an existing routine by `"id"` or case-insensitive `"name"` and updates its exercises without wiping workout history.

## Notes on the design

- Weights are stored in kilograms; the display unit (kg / lb) is a setting, so switching never rewrites history. Dumbbell weights are per dumbbell.
- Plate math uses the fewest plates, heaviest closest to the collar (100 kg = 25 + 15 per side, the way competitions load).
- The animations are procedural (2-bone IK skeletons driven by a few key poses) rather than bundled video, so they add almost nothing to the APK size and have no licensing baggage. They live in `ui/figure/` (`AnimsLegs`, `AnimsPush`, `AnimsPull`, `AnimsCore`, `AnimsPower`, `AnimsStretch`; each `FigureAnim` is one movement in one view). `FigurePreviewTest` renders contact sheets to `app/build/previews/`, checks that no limb leaves the canvas or sinks through the floor (`figure_problems.txt`), and `BodyPreviewTest` does the same for the muscle map.
- Mapping an exercise to an animation: `data/io/AnimationMatcher.kt`. It is an ordered rule table, first match wins, with regression tests in `AnimationMatcherTest`. `ExerciseLibraryTest` writes `app/build/previews/uncovered.txt` (library entries with no demo) and `assignments.txt` (what every exercise got), which is the quickest way to audit a change.
- The workout notification is a foreground service (`notify/WorkoutService`); its text comes from the pure `NotificationPlanner`, the rest countdown is the system's own chronometer (so it needs no per-second updates), and its Complete set button is `QuickLog.completeNextSet`.
- Phone and watch talk through the Wear OS Data Layer. The phone (`wear/WearSyncManager`) publishes one snapshot of the workout (`/ironlog/active_workout`) and only when something the watch shows has changed, because the watch counts the rest down itself from the end time; the watch (`WearFocusViewModel`) sends commands back as messages, which the phone applies one at a time in the order they arrived. `wear/protocol/WearProtocol.kt` exists in both modules and must stay identical (a test in `:wear` fails if it drifts); decoding ignores fields it doesn't know so the phone and the watch can be updated separately.
- Database changes: `AppDatabase` is versioned with explicit migrations (v2 added `supersetId` to workout exercises, v3 added `setPlan` to routine exercises: the detailed sets as `type:weightKg:reps;...`, v7 added `supersetId` to routine exercises); schemas are exported to `app/schemas`. Backups and JSON exports carry the superset ids, and older files still import. A routines file can mark a superset with a `supersetId` label on neighboring exercises (any text, like `"A"`).
- Exercise library changes: the library is `app/src/main/assets/exercise_library.json`, generated by `python tools/build_exercise_library.py path/to/exercises.json`. Bump `ExerciseSeed.VERSION` and installs re-sync (your favorites, hidden flags and attached media are preserved; built-in exercises get their animation re-picked, so matcher improvements reach them; your own exercises keep the animation you gave them).

## Credits

The extra exercises (names, muscles, equipment, instructions) come from [free-exercise-db](https://github.com/yuhonas/free-exercise-db) by yuhonas, released under the Unlicense (public domain). Only its text data is used; none of its images are bundled.

## Not done / ideas

- Direct Google Drive API sign-in and SMB/SFTP backup (the folder picker and WebDAV cover these in practice).
- Cardio (distance/time) tracking, body-weight and measurements log.

## iOS App

The native Swift / SwiftUI iOS app lives in [`ios/`](ios/README.md) with unified Forgejo CI and release workflows.
