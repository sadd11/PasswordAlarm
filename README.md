# PasswordAlarm

An Android app that sounds an alarm after an incorrect lock screen password attempt. Built with Kotlin and Material 3. To switch between English and Russian, open **Settings** at the top of the app. The author credited in the original app is **wafuv**.

## Download the app

Download the signed APK from the [latest GitHub release](https://github.com/sadd11/PasswordAlarm/releases/latest).

## GitHub Actions builds

The build runs on GitHub on pushes to `main` and manually through **Actions > Build Android APK > Run workflow**. The workflow builds a signed release APK, runs Android Lint, verifies the APK signature, and checks that debugging is disabled.

Open [Actions](https://github.com/sadd11/PasswordAlarm/actions), select a successful **Build Android APK** run, and download the **PasswordAlarm-release** artifact at the bottom of the page. Extract the ZIP to get `app-release.apk`. Lint reports are available in the separate **lint-reports** artifact. Artifacts are retained for 30 days; downloading requires signing in to GitHub and having access to the repository.

If you previously installed a debug APK, uninstall it before installing the release APK because their signing keys differ. Uninstalling removes the app's settings; revoke device administrator access first if necessary.

## Features

- A built-in siren or a custom audio file selected through the system document picker.
- A custom audio file plays once. The built-in siren loops for 15 seconds, including when a custom file cannot be opened. The app uses maximum alarm volume during playback and restores the previous volume when playback ends.
- A successful password attempt or tapping **Stop** ends playback early.
- A **Test** button that works independently of the protection switch.
- A foreground service with an ongoing notification and an attempt to restart after reboot when protection is enabled.
- Shortcuts to battery, notification, and autostart settings.

## Installation and setup

Requires Android 8.0 (API 26) or later. Application ID: `com.wafuv.passwordalarm`.

1. Install the built APK and open the app.
2. Tap **Grant administrator access** under **Device administrator** and approve the system request. Then turn on **Enable protection**. You can also turn on protection first to open the permission request. The app uses the `watch-login` policy to receive failed and successful unlock events.
3. On Android 13 or later, grant notification permission using the corresponding button.
4. If needed, disable battery restrictions and allow autostart in your device manufacturer's settings.
5. Choose an audio file or keep the built-in siren. **Test** plays your file once or the built-in siren for 15 seconds. Tap **Stop** to end playback early.

Before uninstalling, revoke device administrator access in your system security settings. Turning off protection in the app does not revoke this access.

## Limitations

Alarm activation depends on Android delivering `DeviceAdminReceiver` events and on device firmware restrictions. Operation with biometric authentication, before the first unlock after reboot, or on every Android version is not guaranteed. Opening the autostart settings page does not grant permission automatically: check the setting yourself. The app does not read or store the entered password and does not request internet access.

## Build locally

The project uses JDK 17, Gradle 8.9, Android Gradle Plugin 8.5.2, Kotlin 1.9.24, Android SDK Platform 34, and Build Tools 34.0.0. Both `compileSdk` and `targetSdk` are 34. Gradle Wrapper is included, so a separate Gradle installation is not required. The first build requires access to dependency servers.

Install the JDK and Android SDK, then set the SDK location in `local.properties` (this file is not committed):

```properties
sdk.dir=E:/AndroidSDK
```

For a signed release, set these environment variables before building:

| Variable | Value |
| --- | --- |
| `ANDROID_KEYSTORE_PATH` | Absolute path to your release keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Signing key alias |
| `ANDROID_KEY_PASSWORD` | Signing key password |

GitHub Actions restores the keystore from the `ANDROID_KEYSTORE_BASE64` repository secret and uses the other three values from secrets with the same names. Keep the signing key and passwords backed up securely: future app updates must use the same key. The local backup is in the ignored `artifacts/signing/` directory, with credentials in `credentials.json`; these files are not included in the repository or APK artifacts.

Windows PowerShell:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat assembleRelease lintRelease --console=plain
```

Linux/macOS:

```sh
chmod +x gradlew
./gradlew assembleRelease lintRelease --console=plain
```

If the project path contains Cyrillic characters, pass `-Pandroid.overridePathCheck=true`. This disables the AGP path check; if tools still fail, move the project to a directory with an ASCII path.

Signed output: `app/build/outputs/apk/release/app-release.apk`. This release APK has debugging disabled and is signed with the configured release key. Without `ANDROID_KEYSTORE_PATH`, local builds produce `app-release-unsigned.apk`, which must be signed before installation. Lint report: `app/build/reports/lint-results-release.html`.

Install on a connected device using ADB:

```sh
adb install -r app/build/outputs/apk/release/app-release.apk
```

The original archive's Termux instructions are preserved in English in [BUILD_TERMUX.md](BUILD_TERMUX.md). That build method has not been verified separately.

## Project structure

- `MainActivity.kt`: settings and user interface.
- `AdminReceiver.kt`: failed and successful password events.
- `AlarmPlayer.kt`: audio playback and volume restoration.
- `KeepAliveService.kt`: foreground service and notification.
- `BootReceiver.kt`: service startup after system events.
- `app/src/main/res/raw/siren.wav`: built-in siren.

All Kotlin files are in `app/src/main/java/com/wafuv/passwordalarm/`.
