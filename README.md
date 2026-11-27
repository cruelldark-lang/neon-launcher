# Neon Launcher
Cyberpunk Android home screen (neon purple and white). Android 8.0+.

## Build
**Android Studio:** open this folder, let it sync, then Build > Build APK(s).

**GitHub Actions:** push the folder contents (including `.github`) to a repository.
Open the Actions tab, open the finished "Build APK" run, download `NeonLauncher-apk`,
unzip it and install `app-debug.apk`.

## Use
- Swipe up or tap the arrow for the app drawer; type to search
- Long-press an app to pin it to the bottom row (max 5), view info or uninstall
- Tap the weather card to set your town (sent to open-meteo.com to get the weather)
- Long-press the wallpaper for settings, default home app and weather town

Colors are set in `MainActivity.java`, `Wallpaper.java` and `styles.xml`.
