# Tracecraft Android

The native Tracecraft application is in `android/`. It uses Kotlin, Jetpack
Compose, and Material 3, with feature-based MVVM, repository interfaces, a
manual app-container dependency injection setup, and Navigation Compose. The
Dart/Flutter source files in this folder are retained but are not used to
build the native Android application. Shared Material 3 components and the
blue-and-white theme live under `android/app/src/main/kotlin/com/tracecraft/app`.
The animated splash leads into swipeable lost-item, found-item, and missing-pet
onboarding pages; onboarding completion is saved locally.

The authenticated experience includes email/password login and registration,
a dashboard, reports, title search, notifications, profile/sign-out, and an
administrator dashboard for user management, report statistics, moderation,
and audit history. Reports, profiles, and device tokens use Firestore; profile
and report photos use Firebase Storage; FCM handles device tokens and alerts.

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

## Firebase setup

Register `com.tracecraft.app` in your Firebase project, enable Email/Password
authentication and its verification/reset email templates, and add Firestore,
Storage, and Cloud Messaging. Install Node.js 22 and the Firebase CLI, then
from this directory run
`firebase deploy --only firestore,storage,functions:tracecraft`. This deploys
`android/firestore.rules`, `android/firestore.indexes.json`,
`android/storage.rules`, and the TypeScript Functions in `functions/`.
Functions deployment requires a billing-enabled Firebase project. Download
the app's `google-services.json` to `android/app/google-services.json`.
Registration sends a verification link before sign-in is allowed; the login
screen can resend it and request password resets. The optional phone
number is stored as user-provided profile data and is not phone-verified.
The profile picture is stored at `profiles/{uid}/avatar`, with owner-only
reads and uploads. Report photos are readable by verified users; only the
owner can upload or delete JPEGs, up to 8 MB. Lost/found item reports require an item name and
category, description, date, approximate location, and photograph. Missing-pet
reports capture pet name, animal type, breed, colour, description, photograph,
and last-seen location. Found-item reports also include optional additional
information. Found-pet reports include a found date and contact preference.
Report photos are previewed and compressed to JPEG before upload at
`reports/{uid}/{reportId}.jpg`; upload progress and errors are shown in the
form. Profile statistics count the user's reports in each supported category.
The dashboard supports search, lost/found items, missing/found pets, and recent
community reports. Detail pages show each report's photo, description, ID,
dates, locality, landmark, and status (`ACTIVE`, `UNDER_REVIEW`, `RESOLVED`,
`CLOSED`). All new reports begin in `UNDER_REVIEW` and are hidden from public
search until an administrator approves them; rejection closes them. Owners may
switch approved `ACTIVE` and `RESOLVED` reports. The admin dashboard provides
account management, category/status counts, a report moderation queue,
approval/rejection actions, and audit history. Admin access requires both the
server-assigned Firebase Auth `admin: true` custom claim and an active
`admins/{uid}` record; Cloud Functions also recheck the current Auth account.
Users can flag published reports for spam, fraud, inappropriate content, or
other issues. Duplicate flags are rejected, each user is limited to five flags
per ten minutes, and three distinct flags automatically return a published
report to `UNDER_REVIEW`. All admin and automated decisions are recorded in
`moderationRecords`; report status history remains under
`reports/{reportId}/statusHistory`. Owners can edit
report details, resolve or reopen reports, and delete their report and photo. My
Reports provides All, Lost, Found, Missing pets, Found pets, and Resolved
filters. Private report conversations store message timestamps and read
receipts; only the two participants can access a conversation or its messages.
Contact requests are created by the requesting user and only the report owner
can accept or decline. The functions deliver FCM and persist in-app
notifications for messages, contact requests, report edits/status changes, and
moderation events. Create the `admins/{uid}` record with
`{ "active": true }` after assigning the custom claim through Admin SDK.
Client writes to moderation queues, content reports, moderation records,
status history, and notification creation are denied by Rules. User and
private message data remain owner/participant-only; disabling an account
blocks Firestore access through server-managed account state.

Collections are created when first written: `users`, `reports`,
`conversations`, `conversations/{id}/messages`, `notifications`,
`contactRequests`, `contentReports`, `contentReportRateLimits`,
`moderationQueue`, `moderationRecords`, and `admins`. The checked-in
`android/firestore.indexes.json` covers advanced search, owner report lists,
conversation and notification feeds, and contact request queries. Report forms
request coarse location only to resolve an approximate locality; the locality
can also be entered or edited manually, and device coordinates are never
persisted. Search supports report type, exact item category, normalized exact
locality, posted-date sort order, and cursor pagination.
Firebase Auth restores verified sessions on app launch; sign-out clears the
local session. Add the config file before running the app to verify
connectivity; builds without it remain supported but Firebase operations are
unavailable. The JSON file is git-ignored and must not be committed.

Run Firestore and Storage Rules tests from `functions/` with
`npm run test:rules` (the Firebase emulators require JDK 25 or newer). The
dashboard and callable Functions are protected server-side; a client-side
admin claim check only controls whether the dashboard entry is shown.

