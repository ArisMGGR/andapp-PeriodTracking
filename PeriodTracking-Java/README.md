# Period Tracking (Java)

A simple, private period tracker for Android, written in Java with a Groovy DSL Gradle build. It is a rewrite of the Expo (React Native) app in the parent folder, with the same features and the same backup format, plus one extra: the calendar shows the day of the cycle above each date.

All data stays on your phone. There is no account and no cloud.

## Features

- **Calendar**: a month view (swipe or use the arrows to change month). Period days are filled red, darker for heavier flow. Predicted period days have a dashed red outline, the fertile window is shaded, and days with notes or tags get a dot.
- **Day details**: tap a day to log your period and flow (light / medium / heavy), symptoms, mood, your own custom tags and a note. Changes are saved straight away.
- **Predictions**: the next period and fertile window, from the average of your last 6 cycles (a 28-day cycle until you have logged two periods 15–60 days apart, and a 5-day period until one logged period has ended).
- **Stats**: next period, average cycle and period length, cycle history and most common symptoms.
- **Reminder**: a notification before the predicted period (default 2 days before, at 09:00).
- **Lock**: optional fingerprint / PIN lock using the phone's own screen lock.
- **Languages**: English and Greek, following the phone's language or chosen in Settings.
- **Backup**: export all data to a JSON file (Files, Drive…) and import it again. Backups from the Expo version import too.

## Building (Android Studio)

You need [Android Studio](https://developer.android.com/studio) with the Android 36 SDK. The project uses Gradle 9.4.1 (wrapper included), Android Gradle Plugin 9.2.1 and JDK 17 or newer.

1. **File > Open** and choose this `PeriodTracking-Java` folder.
2. Connect your phone (USB debugging on) or start an emulator, then press **Run**.
3. For an APK file: **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.

From the command line:

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew assembleRelease      # signed with the debug key: fine for your own phone, not the Play Store
./gradlew testDebugUnitTest    # unit tests for dates, prediction and backup
```

Minimum Android version: 8.0 (API 26).

## Project layout

| Path | What it holds |
|---|---|
| `app/src/main/java/.../data/` | Dates, day entries, settings, prediction, backup format, and the data store |
| `app/src/main/java/.../ui/` | Activities and fragments: calendar, day editor, stats, settings, lock screen |
| `app/src/main/java/.../service/` | Reminder scheduling and notifications |
| `app/src/main/res/values/strings.xml` | English text (`values-el/` for Greek) |
| `app/src/main/res/values/colors.xml` | The red and black colours |
| `app/src/test/` | Unit tests |

## Limitations

- Predictions are simple averages. They are estimates only and **must not be used for contraception** or medical decisions.
- Data is stored unencrypted in the app's private storage. The lock hides the app's screens but does not encrypt the data.
- Backup files are plain JSON: anyone with the file can read it.
- Android backup is turned off, so uninstalling the app deletes your data. Export a backup first.
- The app uses the same application ID as the Expo version, so installing it replaces that app, and its data does not carry over. Export a backup from the old app first and import it here.

## License

[MIT](../LICENSE)
