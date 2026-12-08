# IronLog privacy policy

Effective 7 December 2026

IronLog is a workout tracker that keeps your data on your phone. This policy explains what the app stores, when it sends anything off your phone, and the choices you have. The developer is <your name or company> (<your support email>).

## The short version

- IronLog has no accounts, no ads and no analytics, and it does not include any advertising, tracking or crash-reporting code.
- The developer does not receive, collect or sell your data. There is no IronLog server.
- Your workouts leave your phone only if you choose to back up or export them (and then only to the place you pick), or to show the current set on your own watch if you use the watch app.

## What the app stores on your phone

- Your workouts, sets (weight, reps, time, effort rating), notes, routines and any exercises you create.
- Your settings, such as units, colours, bar and plate setup, and backup choices.
- Pictures, GIFs or videos you attach to an exercise (copied into the app's private storage).
- If you set up a NAS backup, the server address, user name and password. The password is encrypted with a key held in the Android Keystore and is never included in Android's own device backups.

All of this stays in IronLog's private storage on your device. Uninstalling the app deletes it. Inside the app, More > Import & export > Erase all workout data deletes your workouts, routines and custom exercises.

## When data leaves your phone

IronLog only transfers data when you ask it to:

1. **Backup to a cloud service or folder.** You pick a folder with Android's system file picker (for example Google Drive, Dropbox, OneDrive or a folder on your phone). IronLog writes a backup file there. It never sees your cloud account password, and the provider's own privacy policy applies to the file once it is there.
2. **Backup to a NAS (WebDAV).** IronLog sends a backup file, and your user name and password for that server, to the address you enter. If you enter an address that starts with http:// the connection is not encrypted, and the app warns you; https:// is encrypted.
3. **Export.** Export to JSON, CSV or a full backup saves a file wherever you choose. What you do with that file is up to you.
4. **Links you paste.** If you attach a picture or video to an exercise by pasting a web link, the app downloads it from that address, so that website can see your phone's IP address like any other web request.

5. **Your watch.** If you install the IronLog watch app (Wear OS), your phone sends the current exercise, weight, reps and rest timer to your paired watch, and the watch sends your button presses (complete set, change weight or reps, skip rest) back, along with your heart rate if you allow it (see Permissions). This travels between your own two devices through Google's Wear OS service on your phone and watch, and does not go to the developer.

IronLog does not send your data to the developer or to any third party on its own.

Your phone's operating system may also include IronLog's data in Android's automatic backup to your own Google account if you have that turned on in Android settings. That is controlled by Android and your Google account, not by IronLog.

## Permissions

- **Internet and network state:** for the optional NAS backup and for links you paste.
- **Notifications and foreground service:** to show the ongoing workout notification (with the Complete set and Skip rest buttons) while a workout is in progress. You can turn it off in More.
- **Vibrate:** the rest-timer buzz.
- **Run at start-up and keep awake:** used by Android's scheduler (WorkManager) so a scheduled backup can run. They are not used for anything else.
- **Heart rate (watch app only):** if you allow it, the watch reads your heart rate while the watch app is on screen and shows it. During a workout it also sends the reading to your phone, through Google's Wear OS service, so the phone's workout screen can show it live. It is not saved in your history, not included in backups or exports, and not sent to the developer or anyone else.

IronLog does not ask for your location, contacts, camera, microphone, photos or files beyond the ones you choose in the system pickers.

## Children

IronLog is not directed at children under 13 and does not knowingly collect information from anyone.

## Changes

If this policy changes, the new version will be posted at the same address with a new date.

## Contact

<your support email>
