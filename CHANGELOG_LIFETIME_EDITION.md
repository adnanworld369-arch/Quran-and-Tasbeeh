# Lifetime Edition changelog

- Integrated latest Glorious Purpose Lifetime HTML and Purpose theme audio.
- Removed standalone Doctor AI JS/CSS assets.
- Replaced `JarvisAndroid` WebView bridge registration with `GloriousPurposeAndroid`; removed the old bridge name from the new HTML and native registration.
- Generalised reminder receiver naming while preserving existing reminder preference storage.
- Updated versionName to 4.0.0 and versionCode to 12.
- Updated CI validation and artifact name.
- Preserved applicationId, legacy web storage key and IndexedDB database identity.


## First-page video replacement
- Replaced `app/src/main/assets/loki_multiverse.mp4` with the newly supplied Loki emotional-scene video.
- Kept the first-page embedded video player and existing layout; its local asset path remains unchanged.
- Video is H.264/AAC, 720x1280, about 50 seconds, suitable for Android WebView playback.
