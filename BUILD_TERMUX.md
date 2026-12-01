# Сборка в Termux

1. Пакеты:
   pkg update && pkg upgrade -y
   pkg install -y openjdk-17 gradle aapt2 wget unzip
   gradle -v   # нужен Gradle 8.7 или новее

2. Android SDK:
   mkdir -p ~/android-sdk/cmdline-tools && cd ~/android-sdk/cmdline-tools
   wget https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
   unzip commandlinetools-linux-*.zip && mv cmdline-tools latest
   export ANDROID_HOME=$HOME/android-sdk
   yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses
   $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platforms;android-34" "build-tools;34.0.0"

3. aapt2 от Termux (родной из Gradle не запускается на ARM) и память:
   mkdir -p ~/.gradle
   echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> ~/.gradle/gradle.properties
   echo "org.gradle.jvmargs=-Xmx1g" >> ~/.gradle/gradle.properties

4. Сборка:
   termux-setup-storage
   cd ~/PasswordAlarm
   echo "sdk.dir=$HOME/android-sdk" > local.properties
   gradle assembleDebug --no-daemon

5. APK: app/build/outputs/apk/debug/app-debug.apk
   cp app/build/outputs/apk/debug/app-debug.apk ~/storage/downloads/PasswordAlarm.apk
