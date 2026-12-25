# IronLog (iOS)

Native Swift / SwiftUI workout tracker for iOS, faithfully ported from IronLog for Android:
- **Workout Tracking**: Log sets, reps, weight, RPE, rest timer with automatic countdown.
- **Routines**: Build and customize multi-exercise routines (Push/Pull/Legs presets included).
- **Visual Barbell Plate Calculator**: Dynamic visual barbell representation solving exact plate breakdowns per side.
- **1RM Strength Formulas**: Exact calculations for Epley, Brzycki, Lombardi, Mayhew, O'Conner, and Wathan.
- **Exercise Library**: Preloaded with major compound & isolation lifts, muscle groups, equipment filters, and custom exercise creation.
- **Analytics & Swift Charts**: Weekly volume bar charts and muscle group focus distribution.
- **CSV Export**: Export all workout session history.

## Building & Testing

```bash
# Run unit tests
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer xcrun swift test

# Build iOS release app
DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer xcrun xcodebuild -project IronLog.xcodeproj -scheme IronLog -destination "generic/platform=iOS" CODE_SIGN_IDENTITY="" CODE_SIGNING_REQUIRED=NO CODE_SIGNING_ALLOWED=NO -configuration Release build
```
