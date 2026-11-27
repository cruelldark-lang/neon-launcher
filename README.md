# Neon Launcher
Cyberpunk Android home screen (neon purple and white). Android 8.0+.

## Build
**Android Studio:** open this folder, let it sync, then Build > Build APK(s).

**GitHub Actions:** push the folder contents (including `.github`) to a repository.
Open the Actions tab, open the finished "Build APK" run, download `NeonLauncher-apk`,
unzip it and install `app-debug.apk`.

## Use
- Press Home and choose Neon Launcher (or long-press SYS to pick the default home app)
- Swipe up or tap ALL APPS for the drawer; type to search
- Long-press an app to pin it (max 5), view info or uninstall
- Tap SYS for system settings

Colors are set at the top of `MainActivity.java`, in `GridBackground.java` and `styles.xml`.
