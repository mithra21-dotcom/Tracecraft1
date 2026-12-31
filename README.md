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
      kotlin/com/tracecraft/app/
        core/di/                  # App container and dependency wiring
        core/navigation/          # Navigation graph and destinations
        core/ui/components/       # Shared Material 3 components
        feature/auth/             # Email/password sign-in and registration
        feature/dashboard/        # Search, report categories, and recent reports
        feature/notifications/    # FCM device registration and notifications
        feature/onboarding/       # Intro pages and completion persistence
        feature/profile/          # Account details and sign-out
        feature/reports/          # Category-specific Firestore reports and photos
        feature/search/           # Report search
        feature/splash/           # Animated launch experience
        ui/theme/                 # Compose theme
      res/                        # Android resources
  gradle/wrapper/                 # Pinned Gradle wrapper configuration
  app/build.gradle.kts            # Android SDK, app ID, and Compose dependencies
  build.gradle.kts                # Android and Kotlin plugin versions
  settings.gradle.kts             # Native Gradle project setup
```

The existing Dart source files under `Source-Code/lib` are retained but are
not part of the native Android build.

## Firebase setup

The app uses Firebase Authentication (Email/Password), Cloud Firestore,
Cloud Storage, and Firebase Cloud Messaging. To enable them:

1. Create a Firebase project and register an Android app with application ID
   `com.tracecraft.app`.
2. Enable **Email/Password** in Firebase Authentication and keep the email
   verification and password-reset email templates enabled.
3. Add the Firestore database and Storage bucket. Configure rules so signed-in
   and email-verified users can read reports, users can only create or modify
   their own reports, and each user can create/access only their own
   `users/{uid}` profile and `users/{uid}/devices/{deviceId}` token documents.
   Allow profile creation during registration before email verification;
   require verification for report access and device-token writes. Allow
   verified users to read profile pictures and only the owner to upload to
   `profiles/{uid}/avatar` or `reports/{uid}/{reportId}.jpg`; restrict report
   uploads to JPEG images no larger than 8 MB.
4. Download the Android `google-services.json` and place it at
   `Source-Code/android/app/google-services.json`.
5. Build and run the app on an Android device or emulator with network access.
   The notification screen requests Android 13+ notification permission.

The Google Services Gradle plugin is applied only when that configuration file
exists. Therefore the project builds without Firebase configuration, but
authentication, Firestore, Storage, and FCM cannot connect until a valid file
is added and the corresponding Firebase services and rules are enabled. The
configuration file is git-ignored; do not commit it. Registration sends an
email verification link before sign-in is allowed, and the login screen can
request password resets. The optional, unverified contact number is stored in
the user's `users/{uid}` profile. Firebase Authentication restores verified
sessions across app launches; signing out clears the local session. The app
stores reports in `reports` and device tokens under
`users/{uid}/devices/{deviceId}`. The dashboard lists recent reports and links
to filters for lost items, found items, missing pets, and found pets. Profile
statistics use Firestore aggregate counts. FCM sending should be performed by
a trusted server, not by embedding server credentials in the Android app.
Report forms capture item name/category, description, date and approximate
location, or pet details and last-seen/found location. Found-pet reports also
capture a found date and contact preference. Photographs are previewed,
compressed to JPEG before upload, and stored under the signed-in owner's
Firebase Storage path with upload progress and error feedback.
Approximate location uses coarse device permission and reverse-geocodes to a
locality; users can enter or edit that locality manually. Coordinates are not
stored. Search supports report type, exact item category, normalized exact
locality, posted-date sorting, and cursor-based pages. Firestore may request a
composite index for a combination of equality filters and date ordering; create
the suggested index in Firebase Console when that query is first used.
