# Play Store listing

Copy these into Play Console > Grow > Store presence > Main store listing. Limits are Google's.

## App name (30 max)

IronLog

## Short description (80 max)

Log sets, load the bar, track progress. A workout tracker with no account.

## Full description (4000 max)

IronLog is a no-nonsense workout tracker for lifters. Log weight and reps fast, see exactly which plates to load on the bar, and watch your progress build - with no account, no ads and no tracking.

LOG FASTER
• Sets start empty with last time's weight and reps shown faintly. Type over them, or tick the set to take them as they are.
• Tap last time's numbers to copy them into the set.
• Warm-up, drop and failure sets come back marked W, D and F every time.
• Supersets, notes on any exercise, RPE for the sets that matter, swipe a set to delete it.
• A rest timer that keeps running, and a notification with a Complete set button so you can log without opening the app.
• Focus mode: one set at a time with big buttons.

ROUTINES YOUR WAY
• Simple (sets and reps) or Detailed (every warm-up, weight and rep spelled out). Switch any exercise between them whenever you like.
• Start the suggested next workout, any routine, or an empty workout.

LOAD THE BAR
• Tap the scale icon to see which plates go on each end of the bar, using only the plates you own.
• Set your bars and plates, pick your plate colors, and use kg or lb.

A LIBRARY THAT SHOWS YOU
• About 900 exercises with the muscles worked, step-by-step instructions and a looping cartoon demo, with side and front views for many.
• Muscle maps show what each exercise trains.

SEE YOUR PROGRESS
• Estimated 1RM, top weight, volume and rep records for every exercise, with timeframe filters.
• Every session listed with each set and its estimated 1RM.
• Weekly volume, streaks and a muscle-balance heat map.
• A full summary of every workout you have done.

ON YOUR WRIST (WEAR OS)
• The watch app shows your next set with big weight and reps buttons and a Done button, so you can log between sets without taking your phone out.
• A rest countdown with -15, +15 and skip, and a buzz on your wrist when the rest is over.
• Live heart rate on the watch, and on your phone's workout screen. It is only displayed, never saved.
• The watch follows the workout running on your phone, so it needs the IronLog phone app.

YOUR DATA IS YOURS
• Everything lives on your phone. Export to JSON or CSV, import from Strong and other apps, or back up to your own cloud folder or NAS (WebDAV).
• No account. No ads. No analytics.

## Category and tags

- Application type: App
- Category: Health & Fitness
- Tags (pick from Play's list): Exercise, Weightlifting / Strength training, Fitness tracker

## Contact details

- Email: <your support email - shown publicly on the store page>
- Website: optional (the GitHub repo is private, so leave it blank)
- Privacy policy URL: <see store/PRIVACY.md - it must be a public web page>

## Graphics

| Asset | File | Size |
|---|---|---|
| App icon | `store/graphics/icon-512.png` | 512 x 512 |
| Feature graphic | `store/graphics/feature-graphic-1024x500.png` | 1024 x 500 |
| Phone screenshots (2 to 8) | `store/screenshots/1-today.png` ... `6-stats.png` | 1080 x 2160 |
| Wear OS screenshots (1 to 8) | `store/screenshots/wear/1-set.png` ... `6-idle.png` | 454 x 454 (1:1, 24-bit PNG) |

The screenshots show invented training data, not anyone's real history. The Wear OS ones are plain 1:1 captures of the watch screen with no device frame, text or background added, which is what Play asks for (at least 384 x 384, no transparency). They are made by `tools/wear-screenshots/` (see its README) and can be regenerated whenever the watch screens change. The icon and feature graphic above are shared with the Wear OS release; Play has no separate watch versions of them.

## Closed-testing release notes (500 chars max, per language)

First test build. Please try: starting a workout from a routine, logging sets (tap last time's numbers to copy them), supersets, the Simple/Detailed routine editor, the workout notification (Complete set), and Import & export. Tell me what felt slow, confusing or wrong.

### 1.5.4 release notes, phone (500 chars max)

New: if a workout is left running with no changes for a while, you get a reminder to finish it. It's on by default; pick the time, or turn it off, in Settings > Workout & logging. Fixed: Resume now returns to the workout already open instead of opening a second copy. Tell me if a reminder comes when it shouldn't.

### 1.5.2 and 1.5.3 release notes, phone (500 chars max)

Fixed: a backup to your own server no longer breaks off when you leave the app or the screen goes off, and one that was cut off can't pass for a real backup any more. While restoring, the screen now stays on. Tell me if a backup ever ends with an error.

### 1.5.1 release notes, phone (500 chars max)

New: every superset gets its own color (they take turns, so two back to back never match) in the workout, focus mode, the routine editor and a finished workout. Supersets are now marked in History too, with a colored bar on each card. Tell me if any color is hard to see.

### 1.5.0 release notes, phone (500 chars max)

New: routines can hold supersets (a bar and a Superset with next button in the editor; a workout keeps them). Timed sets (planks, holds) get a stopwatch: the play button in the seconds box, Time it in focus mode, or Start timer in the notification. In focus mode, tap a number to type an exact value; the small +/- label sets finer steps (Settings > Workout & logging). The notification shows your rest or timer. Fixes: instant +/- and no keyboard lag before the bar diagram. Tell me what feels off.

### 1.5.0 release notes, Wear OS (500 chars max)

New: a Time it button on timed sets with a live count, and the weight and seconds steps follow your phone's settings (tap the small +/- label for finer steps). Update the phone app too so the two match. Tell me if the watch ever shows an old set, or its timer disagrees with the phone.

### Wear OS release notes, first test build (500 chars max)

First watch test build. You need the IronLog phone app too. Please try: starting a workout on your phone, then logging sets, changing weight and reps, and skipping or adjusting the rest from your watch; the buzz when a rest ends; and the heart rate on screen (the watch asks for permission the first time). Tell me if the watch ever shows an old set or lags behind the phone.
