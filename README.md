# NextTube — Ultimate Premium Android Video Player

NextTube is a native Kotlin + Jetpack Compose + Material 3 local video player powered by **Android Media3 (ExoPlayer & MediaSession)**. Every feature is unlocked permanently by default—no tiers, no ads, no locks.

## Architecture
- **UI Layer**: Jetpack Compose + Material 3 (`HomeScreen`, `ShortsScreen`, `LibraryScreen`, `SearchScreen`, `PlayerScreen`, `SettingsScreen`)
- **Playback Layer**: `NextTubePlayerManager` + `AudioEffectsManager` (Media3 ExoPlayer, hardware `Equalizer` & `BassBoost`)
- **Service Layer**: `PlaybackService` (`MediaSessionService` for background, lock-screen, Bluetooth, and audio focus handling)
- **Data & Database Layer**: Room (`video_history`, `favorites`, `playlists`, `playlist_videos`, `search_history`), Jetpack DataStore (`SettingsDataStore`), `MediaStoreVideoDataSource`, and Storage Access Framework (SAF)

## Build Instructions (Android Studio)
1. Open the `NextTube/` folder in **Android Studio Ladybug (2024.2)** or newer with **JDK 17** and **Android SDK 35**.
2. Let Gradle sync dependencies from Google Maven & Maven Central.
3. Run `./gradlew assembleDebug` (or click **Run**) to build the APK.
