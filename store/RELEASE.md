# Releasing IronLog to Google Play closed testing

Application id `com.naryzach.ironlog` (phone and watch) · phone 1.2.1 (versionCode 5), watch 1.2.1 (versionCode 7) · targets Android 16 (API 36) · min Android 8.0 (API 26) on the phone, Wear OS 3 (API 30) on the watch. The watch app is covered in section 8.

What I could not do for you: anything that needs your Google Play developer account. Everything below is ready to paste or upload.

## 0. Before you start

1. **Back up the upload key.** `keystore/ironlog-upload.jks` and its passwords in `keystore.properties` exist only on this PC (both are git-ignored). Copy both to a password manager or an offline drive. With Play App Signing (step 3) a lost upload key can be reset through Google support, but it costs days.
2. **Account type matters.** If your developer account is a *personal* account created after November 2023, Google requires a closed test with **at least 12 testers opted in for 14 continuous days** before it lets you apply for production. Organisation accounts are exempt. Check the exact current rule in Play Console under Testing > Closed testing; I could only confirm it from third-party summaries.
3. **Privacy policy URL.** Play requires a public web page. `store/PRIVACY.md` is the text; fill in the two placeholders and host it somewhere public (a GitHub Pages site, a public gist, or your own page). The GitHub repo is private, so its files can't be used directly.

## 1. Build the bundle

```
gradlew.bat :app:bundleRelease
```

Upload `app/build/outputs/bundle/release/app-release.aab` (signed with the upload key). The R8 mapping file travels inside the bundle, so crash reports are readable in Play Console without extra steps.

Every upload needs a higher `versionCode` in `app/build.gradle.kts` than the one before (versionName is only a label).

## 2. Create the app

Play Console > Create app: name **IronLog**, default language English (United States), **App**, **Free**, accept the declarations.

## 3. Release signing

Test track > Create new release > when asked, **use Play App Signing** (recommended) and upload the `.aab`. Google then re-signs the app with its own key; the upload key above only proves the upload is yours. Upload certificate SHA-256 for reference:

`A2:C4:0F:3E:74:BC:00:2A:70:90:01:28:65:A8:8A:FF:97:03:F6:D6:99:A2:C5:78:B3:5B:B2:CE:E5:EF:31:8A`

## 4. App content (Policy > App content)

| Section | Answer |
|---|---|
| Privacy policy | your hosted URL |
| Ads | No ads |
| App access | All functionality available without special access (no login) |
| Content rating | Complete the IARC questionnaire. Category: utility/other. Answer No to violence, sexual content, language, drugs, gambling, user-generated content that others see, and location sharing. Expect "Everyone". |
| Target audience | 18 and over (simplest; avoids the Families policy). 13+ also works. |
| News app | No |
| Government app | No |
| Financial features | None |
| Health apps | Choose the fitness/workout option. The app gives no medical advice, does not read Health Connect, and does not diagnose or treat anything. The watch app reads the heart-rate sensor (the `BODY_SENSORS` / `READ_HEART_RATE` permission, whichever the watch's Wear OS version uses) only to show the live number on the watch screen; it is not stored or sent anywhere. Play may ask about that permission when you add the Wear OS app. |
| Advertising ID | Not used (the app does not request the AD_ID permission) |
| Data safety | see below |
| Foreground service permissions | see below |

### Data safety

The app has no server and no SDKs that send anything to the developer or to third parties.

- Does the app collect or share any of the required user data types? **No.**
- The watch app's heart rate is shown on the watch only: it is not stored, not sent to the phone and not shared. I believe Play treats data that is only processed on the device and never leaves it as not collected, but check that against the current wording of the Health info section before you answer.
- Syncing the current workout between the phone and the user's own watch goes through Google's Wear OS data layer, not to the developer.
- Optional backups and exports go to a destination the user picks (their own cloud folder or NAS), started by the user. I believe Play does not count that as the developer collecting data, but you are the one declaring it, so read Play's current definition of "collect" before you submit.
- Security practices: data is not collected, so "encrypted in transit" and "deletion request" questions do not apply; users can delete everything inside the app (More > Import & export > Erase all workout data) or by uninstalling.

### Foreground service declaration

The service type is `specialUse` (property `workout_in_progress_notification`). Play will ask you to describe it. Suggested text:

> While a workout is in progress, IronLog shows an ongoing notification with the current exercise, weight and reps, a rest-timer countdown, and Complete set and Skip rest buttons, so the user can log a set without opening the app. It runs only while a workout is active, starts only from the user starting a workout, and stops when the workout is finished or cancelled. It does no background work beyond keeping that notification current, and the user can switch it off in More.

If Play asks for a demonstration video, record: start a workout from a routine, pull down the notification, tap Complete set, watch the rest countdown, finish the workout and see the notification disappear.

## 5. Store listing

Everything is in `store/listing.md`; graphics in `store/graphics/`, phone screenshots in `store/screenshots/`, watch screenshots in `store/screenshots/wear/`.

## 6. Closed testing

1. Testing > Closed testing > Create track (the default "Closed testing" is fine).
2. Testers: create an email list (up to 100 addresses) or use a Google Group. Testers need a Google account that works with the Play Store.
3. Create new release, upload the `.aab`, paste the release notes from `store/listing.md`, save, **Send for review**. Review commonly takes a few days the first time.
4. Send testers the **opt-in link** shown on the track page. They must open it, tap "Become a tester", then install from the Play Store link. "Invited" is not "opted in": only testers who accept count.
5. Keep 12 or more testers opted in for 14 days in a row (personal accounts after Nov 2023). If the count drops below 12 the clock may restart, so invite a few extra.
6. After the 14 days, Dashboard > **Apply for production** and answer Google's questions about the test.

## 7. Updating later

Raise `versionCode`, run `gradlew.bat :app:bundleRelease`, upload to the same track, add release notes.

## 8. The Wear OS app

The watch app is the `:wear` module. It uses the same application id as the phone app, so it belongs in the **same Play listing** as a separate Wear OS release (Google recommends this: it shares the reviews and ratings). Google's guide: https://developer.android.com/training/wearables/packaging. I could not click through the Play Console for you, so the menu names below follow that guide and may have moved.

1. **Build:** `gradlew.bat :wear:bundleRelease` gives `wear/build/outputs/bundle/release/wear-release.aab`. It is signed with the same upload key as the phone bundle (same certificate SHA-256 as in section 3, checked), so Play re-signs both with the one app-signing key. In Android Studio: Gradle panel > IronLog > :wear > Tasks > build > bundleRelease.
2. **Version code:** Play needs a watch version code that is unique across all form factors, so the watch can never reuse a number a phone upload has used. Today they are 7 (watch) and 5 (phone), which is fine, but a phone bump to 7 would collide with the watch. Keep the two ranges apart (Google suggests an independent scheme per form factor, for example starting with the target SDK) and never reuse a number across the two.
3. **Add the form factor:** Test and release > Advanced settings > Form factors > Add form factor > Wear OS.
4. **Upload** `wear-release.aab` as a release for the Wear OS form factor on the same track as the phone app. Once a release is in closed testing, opt in to Wear OS and accept the Wear OS review policy in Advanced settings, then start the rollout. The phone and watch releases are uploaded and reviewed separately.
5. **Store listing > Wear OS screenshots:** upload `store/screenshots/wear/1-set.png` to `6-idle.png` (454 x 454, 1:1, 24-bit PNG, no frame or added text, invented data). Play needs at least one and accepts up to eight. The text, icon and feature graphic are shared with the phone listing. The watch release notes are in `store/listing.md`.
6. **Declarations:** the watch asks for the heart-rate permission (`BODY_SENSORS` on older Wear OS, `READ_HEART_RATE` on newer; whichever the watch uses). The Health apps row and the Data safety bullets in section 4 already cover it: shown on the watch only, never stored or sent. Play may ask about the permission when you add the Wear OS app.
7. **Who gets it:** the watch app declares itself non-standalone (it needs the phone app). Google's guide says such an app is still downloadable from Play but is not usable without its phone companion; people can install it from the watch's Play Store or remotely from the phone or desktop Play Store. The guide does not say whether installing the phone app also installs the watch app by itself, so check that with a tester's phone and watch before relying on it.
8. **Tiles and complications:** the watch app has neither. Play recommends a Tiles screenshot only if you offer Tiles. A "next set" or "start workout" tile would be a natural addition later.
9. **Regenerating the screenshots** after a watch UI change: boot the Wear OS emulator and run `powershell -File tools\wear-screenshots\make-screenshots.ps1` (see `tools/wear-screenshots/README.md`). Look at every frame before uploading; the README lists the mistakes to look for.

## 9. Known gaps to be aware of

- **Not tested on Android 16 itself.** The app is built against and targets API 36 and was tested on an Android 15 (API 35) emulator. Install it on a real phone, ideally Android 14 or newer, before inviting testers.
- **The watch app has only been run on a Wear OS emulator.** What was checked there: every screen, the rest-end buzz, the heart-rate permission and sensor start and stop. What was not checked on real hardware: live updates arriving from the phone while the watch app is open, taps on the watch changing the phone, and real heart-rate readings. Try those on a real phone and watch (a closed-testing install is the easiest way) before inviting testers.
- **Cleartext (http) NAS addresses are allowed** because many home NAS devices have no certificate; the app warns about it. Play may flag `usesCleartextTraffic` in its pre-launch report; it is a deliberate choice.
- **Play's pre-launch report** runs the app on real devices after upload and lists crashes and accessibility issues. Read it before inviting testers.
