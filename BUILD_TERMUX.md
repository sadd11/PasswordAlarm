# Building in Termux

These instructions were included in the original archive. This build method has not been verified separately.

1. Install the packages:

   ```sh
   pkg update && pkg upgrade -y
   pkg install -y openjdk-17 gradle aapt2 wget unzip
   gradle -v   # Gradle 8.9 is used by this project
   ```

2. Install the Android SDK:

   ```sh
   mkdir -p ~/android-sdk/cmdline-tools && cd ~/android-sdk/cmdline-tools
   wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
   unzip commandlinetools-linux-*.zip && mv cmdline-tools latest
   export ANDROID_HOME=$HOME/android-sdk
   yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses
   $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platforms;android-34" "build-tools;34.0.0"
   ```

3. Configure the Termux version of aapt2 (the version downloaded by Gradle does not run on ARM) and the memory limit:

   ```sh
   mkdir -p ~/.gradle
   echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> ~/.gradle/gradle.properties
   echo "org.gradle.jvmargs=-Xmx1g" >> ~/.gradle/gradle.properties
   ```

4. Configure the signing environment variables listed in [README.md](README.md#build-locally), then build the release APK:

   ```sh
   termux-setup-storage
   cd ~/PasswordAlarm
   echo "sdk.dir=$HOME/android-sdk" > local.properties
   chmod +x gradlew
   ./gradlew assembleRelease --no-daemon
   ```

5. Copy the APK to Downloads:

   ```sh
   cp app/build/outputs/apk/release/app-release.apk ~/storage/downloads/PasswordAlarm.apk
   ```
