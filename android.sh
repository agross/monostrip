# Shared by the app and theme APK builds.
sdk="${ANDROID_HOME:-$PWD/.sdk}"
bt="$sdk/build-tools/35.0.0"
if [[ ! -d "$bt" ]]; then bt="$sdk/build-tools/android-15"; fi
jarpath="$sdk/platforms/android-35/android.jar"
# renovate: datasource=maven depName=dev.rikka.shizuku:api
SHIZUKU_VERSION=13.1.5
libs=".sdk/shizuku/$SHIZUKU_VERSION"
