# Tracecraft

Tracecraft is a native Android application built with Kotlin and Jetpack
Compose. Its Android project is maintained in `Source-Code/android`.

## Requirements

- JDK 17 or newer
- Android SDK Platform 36 and Android SDK Build-Tools

Open `Source-Code/android` in Android Studio to install missing SDK components,
or set `ANDROID_HOME` to your Android SDK location.

## Build

From the repository root, run:

```powershell
cd Source-Code\android
.\gradlew.bat :app:assembleDebug
```

The debug APK is written to
`Source-Code/android/app/build/outputs/apk/debug/app-debug.apk`.

## Project layout

```text
Source-Code/android/
  app/
    src/main/
      kotlin/com/tracecraft/app/  # Kotlin and Compose UI
      res/                        # Android resources and app theme
  gradle/wrapper/                 # Pinned Gradle wrapper configuration
  app/build.gradle.kts            # Android SDK, app ID, and Compose dependencies
  build.gradle.kts                # Android and Kotlin plugin versions
  settings.gradle.kts             # Native Gradle project setup
```

The existing Dart source files under `Source-Code/lib` are retained but are
not part of the native Android build.
