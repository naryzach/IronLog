# Releasing IronLog to Google Play closed testing

Application id `com.naryzach.ironlog` (phone and watch) · phone 1.4.0 (versionCode 12), watch 1.4.0 (versionCode 13) · targets Android 16 (API 36) · min Android 8.0 (API 26) on the phone, Wear OS 3 (API 30) on the watch. The watch app is covered in section 8.

What I could not do for you: anything that needs your Google Play developer account. Everything below is ready to paste or upload.

## 0. Before you start

1. **Sign with the right upload key, and back it up.** The bundles of 15 November 2026 (`app/release`, `wear/release`) are signed with your own key, certificate `CN=Ryan Gustafson` (SHA-256 in step 3), so that is the one Play expects. `keystore/ironlog-upload.jks`, made earlier, is a different key: a command-line build signs with it as long as `keystore.properties` points there, and Play rejects such a bundle. Either build with Android Studio's Generate Signed App Bundle and your own key, or point `keystore.properties` at that key. Keep a copy of the key and its passwords somewhere other than this PC. With Play App Signing a lost upload key can be reset through Google support, but it costs days.
2. **Account type matters.** If your developer account is a *personal* account created after November 2023, Google requires a closed test with **at least 12 testers opted in for 14 continuous days** before it lets you apply for production. Organisation accounts are exempt. Check the exact current rule in Play Console under Testing > Closed testing; I could only confirm it from third-party summaries.
3. **Privacy policy URL.** Play requires a public web page. `store/PRIVACY.md` is the text; fill in the two placeholders and host it somewhere public (a GitHub Pages site, a public gist, or your own page). The GitHub repo is private, so its files can't be used directly.

## 1. Build the bundle

```
gradlew.bat :app:bundleRelease
```

Upload `app/build/outputs/bundle/release/app-release.aab` (signed with the upload key). The R8 mapping file travels inside the bundle, so crash reports are readable in Play Console without extra steps.

Every upload needs a higher `versionCode` than the one before (versionName is only a label). Raise `buildNumber` at the top of `app/build.gradle.kts` by 1; the phone's version code is `2 * buildNumber`, always even. The watch uses odd codes, so the two can never collide (section 8).

## 2. Create the app

Play Console > Create app: name **IronLog**, default language English (United States), **App**, **Free**, accept the declarations.

## 3. Release signing

Test track > Create new release > when asked, **use Play App Signing** (recommended) and upload the `.aab`. Google then re-signs the app with its own key; the upload key above only proves the upload is yours. Upload certificate SHA-256, as read from the 15 November bundles (compare with Play Console > App integrity > Upload key certificate):

`EE:92:40:F3:D5:1B:B1:39:43:B7:76:F5:22:6F:C9:C8:AF:1B:79:1B:E9:43:CE:82:40:5A:77:78:A7:B8:1C:D9`

Check any bundle before uploading it: `keytool -printcert -jarfile path\to\bundle.aab` must show that SHA-256.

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
| Health apps | Choose the fitness/workout option. The app gives no medical advice, does not read Health Connect, and does not diagnose or treat anything. The watch app reads the heart-rate sensor (the `BODY_SENSORS` / `READ_HEART_RATE` permission, whichever the watch's Wear OS version uses) only to show the live number on the watch screen and, during a workout, on the phone's workout screen; it is not stored, and goes nowhere except from the user's watch to the user's own phone. Play may ask about that permission when you add the Wear OS app. |
| Advertising ID | Not used (the app does not request the AD_ID permission) |
| Data safety | see below |
| Foreground service permissions | see below |

### Data safety

The app has no server and no SDKs that send anything to the developer or to third parties.

- Does the app collect or share any of the required user data types? **No.**
- The watch app's heart rate is shown on the watch and, during a workout, sent to the user's own phone to be shown live, through Google's Wear OS data layer. It is not stored, not sent to the developer and not shared. I have not confirmed how Play classifies a watch-to-phone transfer, so read Play's current definition of "collected" for the Health info section before you answer.
- Syncing the current workout between the phone and the user's own watch goes through Google's Wear OS data layer, not to the developer.
- Optional backups and exports go to a destination the user picks (their own cloud folder or NAS), started by the user. I believe Play does not count that as the developer collecting data, but you are the one declaring it, so read Play's current definition of "collect" before you submit.
- Security practices: data is not collected, so "encrypted in transit" and "deletion request" questions do not apply; users can delete everything inside the app (More > Import & export > Erase all workout data) or by uninstalling.

### Foreground service declaration

The service type is `specialUse` (property `workout_in_progress_notification`). Play will ask you to describe it. Suggested text:

> While a workout is in progress, IronLog shows an ongoing notification with the current exercise, weight and reps, a rest-timer countdown, and Complete set and Skip rest buttons, so the user can log a set without opening the app. It runs only while a workout is active, starts only from the user starting a workout, and stops when the workout is finished or cancelled. It does no background work beyond keeping that notification current, and the user can switch it off in More.

If Play asks for a demonstration video, record: start a workout from a routine, pull down the notification, tap Complete set, watch the rest countdown, finish the workout and see the notification disappear.

### Health data permissions (Wear OS app)

When the Wear OS bundle is added, Play Console shows App content > Health data permissions > Vitals with two fields, one for `android.permission.BODY_SENSORS` and one for `android.permission.health.READ_HEART_RATE` (10,000 characters each). Suggested answers, written from what the watch code does:

**`android.permission.BODY_SENSORS`**

> IronLog's Wear OS watch app uses BODY_SENSORS for one thing: to read the watch's heart-rate sensor and show the wearer's current heart rate, in beats per minute, while they log a workout. The number is shown on the watch screen and, during a workout, on the workout screen of the IronLog app on the wearer's own paired phone. The sensor is read only while the IronLog watch app is open on screen: it starts when the app comes to the foreground and stops as soon as the app is closed or leaves the screen. Readings go from the watch to the phone through the Wear OS data layer, are held in memory just long enough to be displayed, and are then discarded. They are not saved on the watch or the phone, not included in backups or exports, not sent to the developer (there is no IronLog server), not shared with any third party, and not used for advertising, analytics or any medical purpose. IronLog does not read or write Health Connect. The permission is requested on the watch when the app is opened. If the user declines, the app works the same and no heart rate is shown.

**`android.permission.health.READ_HEART_RATE`**

> IronLog does not use Health Connect and does not read any stored health records. The watch app declares READ_HEART_RATE because newer versions of Wear OS require it, in place of BODY_SENSORS, before an app may read the watch's live heart-rate sensor; older versions use BODY_SENSORS (declared separately). The use is the same on both: while the IronLog watch app is open on screen, the live heart rate is read from the sensor and shown as a number on the watch screen and, during a workout, on the workout screen of the IronLog app on the wearer's own paired phone. Readings go from the watch to the phone through the Wear OS data layer, are kept in memory only to display that number and are then discarded. They are not saved, not included in backups or exports, not sent to the developer, not shared with any third party, and not used for advertising, analytics or any medical purpose. The permission is requested on the watch when the app is opened. If the user declines, the app works the same without the heart-rate number.

**Changed 7 December 2026:** the watch now sends the reading to the phone. If you pasted the earlier answers (which said it never does) into Play Console, replace them with these.

Both answers match `store/PRIVACY.md` and the Data safety answers above. The claim "newer Wear OS versions require READ_HEART_RATE" is what a Wear OS 7 emulator showed; I have not seen it on real watch hardware, so keep that sentence only if it matches what your watch needs. Play may route `READ_HEART_RATE` through its Health Connect review even though the app only uses the sensor; if it asks for more, answer from the text above.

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

Raise `buildNumber` in `app/build.gradle.kts` (and `versionName` if you want a new label), run `gradlew.bat :app:bundleRelease`, upload to the same track, add release notes.

## 8. The Wear OS app

The watch app is the `:wear` module. It uses the same application id as the phone app, so it belongs in the **same Play listing** as a separate Wear OS release (Google recommends this: it shares the reviews and ratings). Google's guide: https://developer.android.com/training/wearables/packaging. I could not click through the Play Console for you, so the menu names below follow that guide and may have moved.

1. **Build:** `gradlew.bat :wear:bundleRelease` gives `wear/build/outputs/bundle/release/wear-release.aab`. Sign it with the same upload key as the phone bundle (the certificate in section 3), so Play re-signs both with the one app-signing key. In Android Studio: Gradle panel > IronLog > :wear > Tasks > build > bundleRelease.
2. **Version code:** Play needs version codes that are unique across all form factors of the listing, so the watch can never reuse a number a phone upload has used. The scheme: **phone = even, watch = odd.** Each module has a `buildNumber` at the top of its `build.gradle.kts`; the phone's code is `2 * buildNumber` and the watch's is `2 * buildNumber + 1`. Raise the watch's `buildNumber` by 1 for every watch upload (`wear/build.gradle.kts`), and the phone's for every phone upload; they move independently and cannot collide. Today: phone 12, watch 13. If you ever upload a bundle outside this scheme, make sure its code is not one the scheme will reach later.
3. **Add the form factor:** Test and release > Advanced settings > Form factors > Add form factor > Wear OS.
4. **Upload** `wear-release.aab` as a release for the Wear OS form factor on the same track as the phone app. Once a release is in closed testing, opt in to Wear OS and accept the Wear OS review policy in Advanced settings, then start the rollout. The phone and watch releases are uploaded and reviewed separately.
5. **Store listing > Wear OS screenshots:** upload `store/screenshots/wear/1-set.png` to `6-idle.png` (454 x 454, 1:1, 24-bit PNG, no frame or added text, invented data). Play needs at least one and accepts up to eight. The text, icon and feature graphic are shared with the phone listing. The watch release notes are in `store/listing.md`.
6. **Declarations:** the watch asks for the heart-rate permission (`BODY_SENSORS` on older Wear OS, `READ_HEART_RATE` on newer; whichever the watch uses). The Health apps row and the Data safety bullets in section 4 already cover it: shown on the watch and the user's own phone, never stored. Play shows a Health data permissions form (App content > Health data permissions) when you add the Wear OS app; the text to paste, one answer per permission, is in section 4.
7. **Who gets it:** the watch app declares itself non-standalone (it needs the phone app). Google's guide says such an app is still downloadable from Play but is not usable without its phone companion; people can install it from the watch's Play Store or remotely from the phone or desktop Play Store. The guide does not say whether installing the phone app also installs the watch app by itself, so check that with a tester's phone and watch before relying on it.
8. **Tiles and complications:** the watch app has neither. Play recommends a Tiles screenshot only if you offer Tiles. A "next set" or "start workout" tile would be a natural addition later.
9. **Regenerating the screenshots** after a watch UI change: boot the Wear OS emulator and run `powershell -File tools\wear-screenshots\make-screenshots.ps1` (see `tools/wear-screenshots/README.md`). Look at every frame before uploading; the README lists the mistakes to look for.

## 9. Known gaps to be aware of

- **Not tested on Android 16 itself.** The app is built against and targets API 36 and was tested on an Android 15 (API 35) emulator. Install it on a real phone, ideally Android 14 or newer, before inviting testers.
- **The watch app has only been run on a Wear OS emulator.** What was checked there: every screen, the rest-end buzz, the heart-rate permission and sensor start and stop. What was not checked on real hardware: live updates arriving from the phone while the watch app is open, taps on the watch changing the phone, and real heart-rate readings. Try those on a real phone and watch (a closed-testing install is the easiest way) before inviting testers.
- **Cleartext (http) NAS addresses are allowed** because many home NAS devices have no certificate; the app warns about it. Play may flag `usesCleartextTraffic` in its pre-launch report; it is a deliberate choice.
- **Play's pre-launch report** runs the app on real devices after upload and lists crashes and accessibility issues. Read it before inviting testers.
