#!/usr/bin/env bash
# Run after build.sh on a connected Android 13+ device or emulator.
set -euo pipefail
cd "$(dirname "$0")/../.."
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
export PATH="$JAVA_HOME/bin:$PATH"
source ./android.sh
source ./kotlin.sh
out=build/theme
rm -rf "$out/classes" "$out/dex"
mkdir -p "$out/classes" "$out/dex"
compile "$out/classes" "$jarpath:build/classes" tests/theme/*.kt
# The harness subclasses Main and uses members that R8 can remove from the app.
"$bt/d8" --min-api 33 --lib "$jarpath" --output "$out/dex" \
    "$stdlib" "$libs"/*.jar build/classes/de/therightstuff/monostrip/*.class \
    "$out"/classes/de/therightstuff/monostrip/*.class
"$bt/aapt2" link -I "$jarpath" --manifest tests/theme/AndroidManifest.xml -o "$out/check.apk" build/res.zip
zip -jq "$out/check.apk" "$out/dex/classes.dex"
"$bt/apksigner" sign --ks debug.jks --ks-pass pass:android "$out/check.apk"
"$bt/apksigner" verify "$out/check.apk"
if [[ ${1:-} == --assemble-only ]]; then exit 0; fi
package=de.therightstuff.monostrip.themetest
adb install --no-incremental -t "$out/check.apk"
trap 'adb uninstall "$package"' EXIT
adb shell am instrument -w "$package/de.therightstuff.monostrip.ThemeChecks" | tee "$out/results"
grep -q 'theme=passed' "$out/results"
