# Glorious Purpose — Lifetime Edition

This is the refreshed Android Studio source project based on the supplied GitHub-ready 3.4 project.

## Included changes
- Integrated the Lifetime Edition HTML interface and dedicated Purpose overlay.
- Added the Purpose soundtrack as `app/src/main/assets/purpose_theme.mp3` (relative path used by the HTML).
- Replaced the exposed JavaScript bridge name with `GloriousPurposeAndroid`; the HTML uses the new neutral bridge name.
- Removed the separate Doctor AI JavaScript/CSS assets.
- Renamed the Doctor reminder receiver to a generic reminder receiver while retaining its old SharedPreferences namespace so pending reminders are not silently orphaned.
- Updated the Android version to 4.0.0 / versionCode 12.
- Updated GitHub Actions validation and artifact naming.
- Preserved the original applicationId and existing web storage/database identifiers to support in-place update/data continuity.

## Build
Open this folder in Android Studio with JDK 17 and Android Gradle Plugin 8.7.3. Or run `gradle clean assembleDebug` with Gradle 8.9 and Android SDK platform 35 installed. GitHub Actions can build the debug APK on push or manual dispatch.

## Before installing
1. Export a JSON backup from the currently installed app.
2. Keep the original APK and source ZIP as rollback copies.
3. Install the new APK as an update only if signed with the same signing key as the installed app. The supplied source does not include a private release keystore; a locally generated debug APK will not necessarily update a differently signed existing install.
4. Restore/verify the JSON backup and test notifications, file export/import, lock music, Purpose audio and reminders on the phone.

## Important limitations
- This source package is prepared for building; an APK was not built in this environment because a local Android SDK/Gradle installation was not available.
- Android runtime behaviour has not been device-tested.
- The old `gp_doctor_reminders` preference namespace is intentionally retained to avoid losing already scheduled reminder data; the reminder feature itself is now generic.
- Existing appId `com.adnanworld.jarvisai.fixed` and legacy web storage keys remain for compatibility. The legacy applicationId is retained solely so the new build can update an existing installation; the Java namespace and UI are renamed.
- Browser/WebView storage is finite. Export backups regularly; no local-only app can guarantee permanent data retention if the device is lost or reset.
- The supplied Loki soundtrack is copyrighted. Personal use is different from public distribution; replace it with licensed audio before publishing/distributing the app.


## First-page video update
The first-page Loki video has been replaced with the user-provided vertical MP4 (H.264 video + AAC audio, 720x1280, approximately 50 seconds). The existing HTML video element continues to use `loki_multiverse.mp4`, so no remote streaming is required.
