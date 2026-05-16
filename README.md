# Jatre Namma Pride

Android Studio Kotlin project generated around the approved Stitch export.

The UI is preserved as the original Stitch HTML/CSS assets under:

`app/src/main/assets/stitch`

The native layer uses Kotlin, MVVM, Jetpack Compose, Firebase Auth, Firestore, Firebase Storage, and a WebView JavaScript bridge to keep the approved visuals intact while making buttons and data flows functional.

## Firebase Setup

1. Create a Firebase Android app with package name `com.jatre.nammapride`.
2. Replace the demo `app/google-services.json` with the real Firebase file before release.
3. Replace `default_web_client_id` in `app/src/main/res/values/strings.xml` with the Web client ID used for Google Sign-In.
4. Enable Firebase Authentication providers:
   - Email/Password
   - Google
5. Create Firestore collections:
   - `Users`
   - `Events`
   - `Stories`
   - `LostFound`
   - `Alerts`
6. Enable Firebase Storage for Lost & Found photo uploads.

## Firestore Fields

`Users`: `uid`, `name`, `email`, `preferredLanguage`, `savedStories`, `savedEvents`

`Events`: `title`, `time`, `location`, `category`, `description`, `liveStatus`

`Stories`: `title`, `description`, `audioUrl`, `imageUrl`, `category`

`LostFound`: `itemName`, `imageUrl`, `description`, `status`, `reportedBy`, `timestamp`

`Alerts`: `title`, `message`, `priority`, `timestamp`

## Build

Open this folder in Android Studio, let Gradle sync, then run the `app` configuration.

This shell did not have Gradle installed, so command-line APK verification could not be run locally here.
