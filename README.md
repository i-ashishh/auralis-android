# Auralis — Offline Hi-Fi Music Player

Native Kotlin + Jetpack Compose + Media3 offline audio player for Android (`com.auralis.offlineplayer`).

## Build an APK locally

Open `auralis/` in Android Studio, or run with Gradle 8.11.1 + JDK 17 + Android SDK 36:

```bash
gradle wrapper
./gradlew assembleDebug
```

Debug APK output path after a local build:

`app/build/outputs/apk/debug/app-debug.apk`

Install on a phone over USB debugging:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a release build (`./gradlew assembleRelease`), configure your own local keystore outside version control; no signing secrets are embedded.

## Offline test flow

1. Copy MP3, FLAC, and WAV files to a folder on your phone.
2. Launch Auralis and grant audio access or pick that folder.
3. Start playback, lock the screen, test notification controls, and enable airplane mode.

## About

## Project ownership

Repository: `i-ashishh` (update this if the project is transferred).


## Build APK using GitHub Actions (no local Android SDK required)

This repository includes a GitHub Actions workflow at
`.github/workflows/android-debug.yml`. Push the project to a GitHub repository,
open **Actions → Build Auralis debug APK**, and run the workflow (or push to
`main`/`master`). When it completes, download the `auralis-debug-apk` artifact.
The APK is a debug build intended for personal testing, not Play Store release.

The workflow uses JDK 17, Gradle 8.11.1, Android SDK platform 36, and runs
unit tests before uploading the APK. A successful CI build proves compilation
and unit tests only; test playback, media permissions, notification controls,
and battery/background behaviour on your actual phone.

## Compatibility notes

- Minimum Android version: Android 8.0 (API 26).
- Target SDK: 36; Android may apply newer edge-to-edge and foreground-service
  behaviour on newer OS versions.
- The app declares no `INTERNET` permission and is designed for local files.
- Android 13+ requests `READ_MEDIA_AUDIO`; Android 12 and below use
  `READ_EXTERNAL_STORAGE`. Folder access can also be granted through the
  system document picker.
- The `.debug` application ID suffix means the debug APK can coexist with a
  separately installed release build.
