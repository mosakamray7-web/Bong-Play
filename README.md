# Bong Play (Android)

Netflix-inspired Android starter app for Bong Play.

## Included
- Portrait-first dark home screen and category navigation
- Demo catalogue placeholders (no streaming URLs bundled)
- Player screen with built-in Media3 playback for direct media/HLS URLs
- Optional hand-off to an installed VLC app
- GitHub Actions workflow to build and publish a debug APK artifact

## Build
Open this folder in Android Studio (Hedgehog or newer), allow Gradle sync, then run the app configuration.

Or push to GitHub. The workflow **Android Debug APK** builds app-debug.apk and uploads it as an Actions artifact.

## Add streams later
Use the Player screen's URL field or extend the catalogue repository. Only add streams you own or are authorized to use. Some HLS sources may fail due to DRM, CORS/server restrictions, expired tokens, or unsupported codecs.

## Important
This is the initial source project, not a compiled/signed release APK. A release APK requires a signing key and release build configuration.
