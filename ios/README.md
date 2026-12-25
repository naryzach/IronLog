# IronLog (iOS)

Native Swift / SwiftUI iOS app for IronLog, brought to parity with Android IronLog v1.5.1 and consolidated under `ios/` in this repository.

## Highlights
- **Dynamic Appearance Engine**: Light / Dark / System mode, 4 background styles (`Clean` default with hairline-outlined cards, `Warm`, `Neutral`, `Pure` OLED), HSL tonal palette generation for custom Accent, Secondary, and Primary/Secondary Muscle colors, and 6 hue-separated `SupersetColors`.
- **4-Tab + Center FAB Navigation**: `Today`, `History`, raised center `Start`/`Resume` FAB, `Stats`, and `More` — with non-blocking active workouts and a `Today` smart suggestion dashboard.
- **Active Workout, Focus Mode & Supersets**: Full table logger + Focus Mode (`60pt` steppers, finer `±` step cycling, timed-set `SetStopwatch`, pinnable `WorkoutStats` bar, 1RM calculator defaulting to the next uncompleted set, collapse-on-drag reordering, monotonic `RestBar`, and superset alternation & color marks across workouts, routines, summaries, and history).
- **Routines & Preset Programs**: Simple and Detailed (`%1RM`/`%TM`/`%TW`) routine modes, routine supersets, Routine JSON import/export (including markdown-fenced AI output), 13 built-in strength programs (Starting Strength, GZCLP, StrongLifts, Greyskull, Texas Method, Madcow, 5/3/1 variants, nSuns, Double Progression), plus custom programs & multi-stage subroutines.
- **Exercise Library, Muscle Map & Plate Calculator**: Expanded exercise library with usage counts, favorites, anatomical front/back `MuscleMap`, `DemoBuilder`, 6 bar types, editable barbell/dumbbell plate inventories, and `PlateCalculator.step()`.
- **Stats & Volume Landmarks**: 12-week bar charts, MEV/MAV/MRV weekly volume zones with 0.5× secondary credit & exclusions, weak-spot routine generator, and proportionally date-spaced per-exercise progress charts.

## Building & Testing

```bash
# Run unit tests
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer swift test

# Build iOS Release app
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer xcrun xcodebuild \
  -project IronLog.xcodeproj -scheme IronLog -configuration Release \
  -destination "generic/platform=iOS" CODE_SIGN_IDENTITY="" CODE_SIGNING_REQUIRED=NO CODE_SIGNING_ALLOWED=NO build
```
