# Neon Launcher
Cyberpunk Android home screen (neon purple and white). Android 8.0+.

## Build
**Android Studio:** open this folder, let it sync, then Build > Build APK(s).

**GitHub Actions:** push the folder contents (including `.github`) to a repository.
Open the Actions tab, open the finished "Build APK" run, download `NeonLauncher-apk`,
unzip it and install `app-debug.apk`.

## Use
- Swipe up for the app drawer; type to search
- Close the drawer: swipe down from the top of the list, or swipe up on the search bar
- Swipe left to right on the home screen to open Google News
- Music card: opens YouTube Music; buttons control the last app that played
- News card: Google News headlines; tap one to read it
- Long-press an app to pin it to the bottom row (max 5), view info or uninstall
- Tap the weather card to set your town (sent to open-meteo.com to get the weather)
- Long-press the wallpaper for settings, default home app, weather town and the
  neon lock screen wallpaper

Colors are set in `MainActivity.java`, `Wallpaper.java` and `styles.xml`.
