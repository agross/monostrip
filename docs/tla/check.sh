#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
export PATH="$JAVA_HOME/bin:$PATH"
mkdir -p build/tla
jar="$PWD/build/tla/tla2tools.jar"
if [[ ! -s "$jar" ]]; then
  curl -fsSL --retry 3 https://github.com/tlaplus/tlaplus/releases/download/v1.8.0/tla2tools.jar -o "$jar"
fi
echo "660e7b331afbf57249801377f8352d12d953c838bf94e1dedd6b4c42bc6766c8  $jar" | shasum -a 256 -c -
android="${ANDROID_HOME:-$PWD/.sdk}/platforms/android-35/android.jar"
cd docs/tla
for cfg in *.cfg; do
  extra=()
  if [[ "$cfg" == LockPolicy.cfg ]]; then
    rm -f ../../build/tla/policy.dump
    extra=(-dump ../../build/tla/policy)
  fi
  java -Xmx1g -XX:+UseParallelGC -cp "$jar" tlc2.TLC -workers 2 "${extra[@]}" -metadir "../../build/tla/${cfg%.cfg}" "${cfg%.cfg}"
done
cd ../..
source ./kotlin.sh
rm -rf build/tla/classes
compile build/tla/classes "$android" docs/tla/Replay.kt src/de/therightstuff/monostrip/LockVisibility.kt
java -cp "build/tla/classes:$android:$stdlib" de.therightstuff.monostrip.Replay build/tla/policy.dump
