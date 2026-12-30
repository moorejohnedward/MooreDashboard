# Moore Dashboard

A home screen dashboard for Android 8 and later (steps and heart rate need Android 14).

**Install or update:** https://github.com/moorejohnedward/MooreDashboard/raw/main/download/MooreDashboard.apk

To publish a new version: raise `versionCode` and `versionName` in `app/build.gradle`, build, then put the APK and its version number in `download/`

- `app/`: the source. Open this folder in Android Studio to change it
- The signing key (`moore.jks`) is not in this repository. Never commit it. Builds need it in the top folder, and its password in `MOORE_KEY_PASS`
- `cli/build.sh`: builds the APK on Ubuntu without Android Studio
- `cli/test/Preview.java`: checks the data parsing and draws the board on a PC

Row heights are set in `Board.java` and repeated in `res/layout/widget.xml`. Change both together.
