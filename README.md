# Neon Launcher
Cyberpunk Android home screen (neon purple and white). Android 8.0+.

## Build
**Android Studio:** open this folder, let it sync, then Build > Build APK(s).

**GitHub Actions:** push the folder contents (including `.github`) to a repository.
Open the Actions tab, open the finished "Build APK" run, download `NeonLauncher-apk`,
unzip it and install `app-debug.apk`.

## Use
- Swipe up: app drawer. Swipe down from its top, or up on the search bar, to close
- Swipe down on home: notification panel (needs notification access)
- Drag left to right: news page (Google News headlines)
- Long-press the empty area for the menu: settings, notifications, live wallpaper,
  lock screen wallpaper, weather town
- Long-press an app to pin it to the bottom row (max 5), view info or uninstall
- Weather town is sent to open-meteo.com. Music buttons control the active player

Notification access is used for the song title and the notification panel only;
nothing is saved or sent.
