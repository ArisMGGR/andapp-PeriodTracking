# Period Tracking

A simple, private period tracker for Android. It works like a calendar where you can mark the days you had your period and write notes, and it predicts your next period.

All data stays on your phone. There is no account and no cloud: the app never sends your data anywhere.

## Features

- **Calendar**: a month view (swipe or use the arrows to change month). Period days are filled red, darker for heavier flow, and predicted period days have a dashed red outline. The fertile window is shaded and days with notes or tags get a dot.
- **Day details**: tap any day to log:
  - whether you had your period, and the flow (light / medium / heavy)
  - symptoms (cramps, headache, bloating, acne, tender breasts, back pain, fatigue, nausea)
  - mood (happy, calm, sad, irritable, anxious, energetic)
  - your own custom symptom and mood tags
  - a free-text note
- **Predictions**: the next period and the fertile window, from the average of your last 6 cycles. Until you have logged two periods 15–60 days apart, a 28-day cycle is assumed, and until one logged period has ended, a 5-day period. Ovulation is estimated 14 days before the next period, with a fertile window of 3 days either side.
- **Stats**: next period, average cycle and period length, cycle history and your most common symptoms.
- **Reminder**: a notification before the predicted period (default 2 days before, at 09:00).
- **Lock**: optional fingerprint / PIN lock using the phone's own screen lock.
- **Languages**: English and Greek, following the phone's language, or chosen in Settings.
- **Backup**: export all data to a JSON file (save it to Drive, Files, email…) and import it again on another phone.

## Building and installing (Android Studio)

You need [Node.js](https://nodejs.org/) 20 or newer and [Android Studio](https://developer.android.com/studio), with **CMake 3.31.6** installed (Android Studio: Tools > SDK Manager > SDK Tools > Show Package Details > CMake 3.31.6). The older default CMake fails on Windows with "Filename longer than 260 characters".

1. Install the dependencies:

   ```bash
   npm install
   ```

2. Generate the `android/` folder (it is generated from `app.json`, so it is not in git):

   ```bash
   npm run prebuild
   ```

3. Open the `android/` folder in Android Studio.
4. Connect your phone (with USB debugging on) or start an emulator, then press **Run**. To get an APK file instead, use **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.

The APK you build this way includes the JavaScript bundle only in a **release** build. For a debug build, the app loads its code from the Metro dev server: run `npm start` first.

To build a release APK from the command line instead:

```bash
cd android
./gradlew assembleRelease
```

The APK is written to `android/app/build/outputs/apk/release/`. It is signed with the debug key, which is fine for installing on your own phone but not for the Play Store.

After changing `app.json` or adding a library with native code, run `npm run prebuild` again.

## Development

```bash
npm start          # Metro dev server (for debug builds)
npm run typecheck  # TypeScript check
npm test           # unit tests for the date, prediction and backup logic
```

Project layout:

| Path | What it holds |
|---|---|
| `src/app/` | Screens (Expo Router): calendar, stats, settings, and the day editor |
| `src/components/` | Calendar grid, lock screen, tag picker, shared UI pieces |
| `src/data/` | Dates, cycle prediction, backup format, and the app's data store |
| `src/services/` | Reminders, fingerprint lock, backup files |
| `src/i18n/strings.ts` | All English and Greek text |
| `src/theme.ts` | The red and black colours |
| `tests/` | Unit tests |

## Limitations

- Predictions are simple averages. They are estimates only and **must not be used for contraception** or medical decisions.
- Data is stored unencrypted in the app's private storage. The lock hides the app's screens but does not encrypt the data.
- Backup files are plain JSON: anyone who has the file can read it. Keep them somewhere private.
- Android's own app backup is turned off, so uninstalling the app deletes your data. Export a backup first.
- The reminder is scheduled for the next predicted period only. It is updated every time you open the app or change your data.

## License

[MIT](LICENSE)
