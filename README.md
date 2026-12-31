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
        feature/admin/            # Admin dashboard, review queue, and account controls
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
3. Add the Firestore database and Storage bucket. Deploy the provided
   `Source-Code/android/firestore.rules` and `Source-Code/android/storage.rules`
   to enforce verified report access, owner-only report changes, and
   participant-only conversation/message access. Profile creation is allowed
   before email verification so registration can save its profile; report,
   device-token, and messaging access requires a verified, active account.
   Profile pictures are readable only by their owner; report photos are
   readable by verified users and writable/deletable only by their owner.
   Report-photo uploads are JPEG-only and limited to 8 MB.
4. Install Node.js 22 and the Firebase CLI. From `Source-Code`, deploy the
   Firestore rules/indexes, Storage rules, and Cloud Functions with
   `firebase deploy --only firestore,storage,functions:tracecraft`. Cloud
   Functions deployment requires a billing-enabled Firebase project.
5. To authorize an administrator, set the Firebase Auth custom claim
   `admin: true` and create `admins/{uid}` with `{ "active": true }` from a
   trusted Admin SDK environment. The backend checks both values and the
   current Auth account state; clients cannot grant roles or write audit data.
6. Download the Android `google-services.json` and place it at
   `Source-Code/android/app/google-services.json`.
7. Build and run the app on an Android device or emulator with network access.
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
a trusted Cloud Function, not by embedding server credentials in the Android
app. The `Source-Code/functions` handlers send FCM alerts for private messages,
contact requests, report-detail/status changes, and moderation activity; they
also persist user-scoped documents in `notifications`.
Report forms capture item name/category, description, date and approximate
location, or pet details and last-seen/found location. Found-pet reports also
capture a found date and contact preference. Photographs are previewed,
compressed to JPEG before upload, and stored under the signed-in owner's
Firebase Storage path with upload progress and error feedback.
Report detail pages show the report ID, photo, description, incident and post
dates, approximate locality, landmark, and status. Statuses are `ACTIVE`,
`UNDER_REVIEW`, `RESOLVED`, and `CLOSED`. New submissions stay private in
`UNDER_REVIEW` until an administrator approves them; rejection closes the
report. Owners can move approved reports between `ACTIVE` and `RESOLVED`;
administrators can review and change report statuses through authenticated
callable functions. Every transition is written to
`reports/{reportId}/statusHistory`; admin actions create `moderationRecords`.
The admin dashboard includes user account controls, report statistics, a
moderation queue, approvals/rejections, and audit history. Users can flag
published content; five flags per user per ten minutes are rate-limited, and
three distinct reporters automatically move a published report into review.
Owners can edit report details, reopen or resolve a
report, and delete the report and photo. The My Reports view filters all,
lost-item, found-item, missing-pet, found-pet, and resolved reports. Private
conversations are scoped to a report and its owner; message reads, sends, and
read receipts are limited to the two participants by Firestore Rules.
Collections are created on first write: `users`, `reports`, `conversations`,
`conversations/{id}/messages`, `notifications`, `contactRequests`,
`contentReports`, `contentReportRateLimits`, `moderationQueue`,
`moderationRecords`, and the server-managed `admins` directory. Deploy the
rules, `firestore.indexes.json`, and Functions before testing these flows.
Approximate location uses coarse device permission and reverse-geocodes to a
locality; users can enter or edit that locality manually. Coordinates are not
stored. Search supports report type, exact item category, normalized exact
locality, posted-date sorting, and cursor-based pages. Firestore may request a
composite index for a combination of equality filters and date ordering; create
the suggested index in Firebase Console when that query is first used.
The checked-in indexes cover the report search filter combinations, owner
report lists, conversation and notification feeds, contact request lists, and
read-receipt queries.

The Firestore and Storage rules can be tested locally with the Firebase
Emulators and JDK 25+ from `Source-Code/functions`:

```powershell
cd Source-Code\functions
npm install
npm run test:rules
```
