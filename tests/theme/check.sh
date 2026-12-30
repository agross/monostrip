#!/usr/bin/env bash
# Run on a connected Android 15+ device or emulator.
set -euo pipefail
cd "$(dirname "$0")/../.."
./gradlew assembleTheme
out=app/build/outputs/apk/fdroid/theme
if [[ ${1:-} == --assemble-only ]]; then exit 0; fi
package=de.therightstuff.monostrip.themetest
adb install --no-incremental -t "$out/app-fdroid-theme.apk"
trap 'adb uninstall "$package"' EXIT
adb shell am instrument -w "$package/de.therightstuff.monostrip.ThemeChecks" | tee "$out/results"
grep -q 'theme=passed' "$out/results"
