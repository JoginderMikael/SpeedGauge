# Speed Gauge

Native Android GPS speedometer written in Java.

## Open and build

1. Open this folder in Android Studio.
2. Install Android SDK Platform 36 when prompted.
3. Sync the project using a Gradle version compatible with Android Gradle Plugin 9.1.0.
4. Build the debug APK using Build > Build APK(s), or run the Gradle task :app:assembleDebug.

The app supports Android 8.0 (API 26) and newer. It requests precise location permission and uses the device GPS provider. Trip tracking runs while the activity is visible. Speed and distance accuracy depend on the device and satellite reception.

## Signing

The separately supplied SpeedGauge.apk was signed with a project-specific key. This source archive excludes that private key. A newly built debug APK will use a different signing key and cannot update the supplied APK in place unless signed with the original key. You can uninstall the supplied app before installing a differently signed build.

## License

This project is licensed under the [MIT License](LICENSE).
