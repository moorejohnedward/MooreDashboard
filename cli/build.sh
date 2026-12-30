#!/bin/bash
# Builds dist/MooreDashboard.apk with Ubuntu's own packages, no Android Studio:
# apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java android-framework-res libandroid-json-org-java
set -euo pipefail
cd "$(dirname "$0")/.."
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
JAR=/usr/share/java/com.android.android-23.jar; RES=/usr/share/android-framework-res/framework-res.apk
CODE=$(grep -oP "versionCode \K\d+" app/build.gradle); NAME=$(grep -oP "versionName \"\K[^\"]+" app/build.gradle)
B=$(mktemp -d); mkdir -p "$B"/{gen,cls,stub} dist
aapt2 compile --dir app/src/main/res -o "$B/res.zip"
sed 's/<manifest /<manifest package="com.moore.dashboard" /' app/src/main/AndroidManifest.xml > "$B/AndroidManifest.xml"
aapt2 link -I $RES --manifest "$B/AndroidManifest.xml" --java "$B/gen" --min-sdk-version 26 --target-sdk-version 34 --version-code "$CODE" --version-name "$NAME" -o "$B/a.apk" "$B/res.zip"
javac --release 8 -nowarn -Xlint:-options -d "$B/stub" $(find cli/stubs -name '*.java')
javac --release 8 -nowarn -Xlint:-options -d "$B/cls" -cp "$B/stub:$JAR" $(find app/src/main/java "$B/gen" -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output="$B/classes.dex" "$B/cls"
(cd "$B" && zip -q a.apk classes.dex)
zipalign -f 4 "$B/a.apk" "$B/b.apk"
apksigner sign --ks moore.jks --ks-pass env:MOORE_KEY_PASS --out dist/MooreDashboard.apk "$B/b.apk"
rm -f dist/*.idsig; rm -r "$B"
apksigner verify --verbose --min-sdk-version 26 dist/MooreDashboard.apk | head -4
