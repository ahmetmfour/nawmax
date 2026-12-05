# HyperIsland Pro V3

HyperOS-inspired floating island for Android 8.0+.

## Build
Open this project in Android Studio (JDK 17, Android SDK 35), or use the included GitHub Actions workflow. The workflow uses the installed Gradle command; Android Studio can also generate a Gradle wrapper.

## Setup on device
1. Install the debug APK.
2. Open HyperIsland Pro and grant display-over-other-apps permission.
3. Enable HyperIsland Pro notification access in Android settings.
4. Allow notifications if Android asks.
5. Tap START HYPERISLAND.

## Notes
- Media sessions depend on notification access and on the media app publishing a session.
- Notification previews are shown locally. Reply and other actions require an app-provided RemoteInput/action; this starter implementation does not yet dispatch replies.
- Call controls, navigation, download tracking, and full Island Studio controls are not implemented in this build. Android/OEM APIs and app-specific actions limit what can be controlled.
- Foreground service notification is required by Android while the overlay service runs.
