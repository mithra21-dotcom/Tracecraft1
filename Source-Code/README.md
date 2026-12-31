# Tracecraft Android

The native Tracecraft application is in `android/`. It uses Kotlin, Jetpack
Compose, and Material 3, with feature-based MVVM, repository interfaces, a
manual app-container dependency injection setup, and Navigation Compose. The
Dart/Flutter source files in this folder are retained but are not used to
build the native Android application. Shared Material 3 components and the
blue-and-white theme live under `android/app/src/main/kotlin/com/tracecraft/app`.
The animated splash leads into swipeable lost-item, found-item, and missing-pet
onboarding pages; onboarding completion is saved locally.

## Requirements

- JDK 17 or newer
- Android SDK Platform 36 and Android SDK Build-Tools

Open `android/` in Android Studio to install missing SDK components, or set
`ANDROID_HOME` to your Android SDK location.

## Build

From this directory, run:

```powershell
cd android
.\gradlew.bat :app:assembleDebug
```

The debug APK is written to
`android/app/build/outputs/apk/debug/app-debug.apk`.

The application ID is `com.tracecraft.app`.

