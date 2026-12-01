# PasswordAlarm

An Android app that sounds an alarm after an incorrect lock screen password attempt. Built with Kotlin and Material 3, with an English interface. The author credited in the original app is **wafuv**.

## Download an APK from GitHub Actions

The build runs on GitHub on pushes to `main`, on pull requests, and manually through **Actions > Build Android APK > Run workflow**. The workflow builds a debug APK and runs Android Lint.

Open [Actions](https://github.com/sadd11/PasswordAlarm/actions), select a successful **Build Android APK** run, and download the **PasswordAlarm-debug** artifact at the bottom of the page. Extract the ZIP to get `app-debug.apk`. Lint reports are available in the separate **lint-reports** artifact. Artifacts are retained for 30 days; downloading requires signing in to GitHub and having access to the repository.

## Features

- A built-in siren or a custom audio file selected through the system document picker.
- A 15-second alarm at maximum alarm volume, with the previous volume restored when playback stops.
- Playback stops after a successful password attempt, when the timer expires, or when you tap **Stop**.
- A **Test** button that works independently of the protection switch.
- A foreground service with an ongoing notification and an attempt to restart after reboot when protection is enabled.
- Shortcuts to battery, notification, and autostart settings.

## Installation and setup

Requires Android 8.0 (API 26) or later. Application ID: `com.wafuv.passwordalarm`.

1. Install the built APK and open the app.
2. Turn on **Enable protection** and approve the system request for device administrator access. The app uses the `watch-login` policy to receive failed and successful unlock events.
3. On Android 13 or later, grant notification permission using the corresponding button.
4. If needed, disable battery restrictions and allow autostart in your device manufacturer's settings.
5. Choose an audio file or keep the built-in siren. **Test** plays a loud alarm for 15 seconds; **Stop** stops it.

Before uninstalling, revoke device administrator access in your system security settings. Turning off protection in the app does not revoke this access.

## Limitations

Alarm activation depends on Android delivering `DeviceAdminReceiver` events and on device firmware restrictions. Operation with biometric authentication, before the first unlock after reboot, or on every Android version is not guaranteed. Opening the autostart settings page does not grant permission automatically: check the setting yourself. The app does not read or store the entered password and does not request internet access.

## Build locally

The project uses JDK 17, Gradle 8.9, Android Gradle Plugin 8.5.2, Kotlin 1.9.24, Android SDK Platform 34, and Build Tools 34.0.0. Both `compileSdk` and `targetSdk` are 34. Gradle Wrapper is included, so a separate Gradle installation is not required. The first build requires access to dependency servers.

Install the JDK and Android SDK, then set the SDK location in `local.properties` (this file is not committed):

```properties
sdk.dir=E:/AndroidSDK
```

Windows PowerShell:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat assembleDebug lintDebug --console=plain
```

Linux/macOS:

```sh
chmod +x gradlew
./gradlew assembleDebug lintDebug --console=plain
```

If the project path contains Cyrillic characters, pass `-Pandroid.overridePathCheck=true`. This disables the AGP path check; if tools still fail, move the project to a directory with an ASCII path.

Output: `app/build/outputs/apk/debug/app-debug.apk`. This is a debug APK signed with an automatically generated debug key, intended for local installation. Publishing requires a separate release signing key. Lint report: `app/build/reports/lint-results-debug.html`.

Install on a connected device using ADB:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The original archive's Termux instructions are preserved in English in [BUILD_TERMUX.md](BUILD_TERMUX.md). That build method has not been verified separately.

## Project structure

- `MainActivity.kt`: settings and user interface.
- `AdminReceiver.kt`: failed and successful password events.
- `AlarmPlayer.kt`: audio playback, timer, and volume restoration.
- `KeepAliveService.kt`: foreground service and notification.
- `BootReceiver.kt`: service startup after system events.
- `app/src/main/res/raw/siren.wav`: built-in siren.

All Kotlin files are in `app/src/main/java/com/wafuv/passwordalarm/`.
