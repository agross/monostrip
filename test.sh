#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
export PATH="$JAVA_HOME/bin:$PATH"
./build.sh
source ./kotlin.sh
classpath="build/classes:$stdlib:${ANDROID_HOME:-$PWD/.sdk}/platforms/android-35/android.jar"
rm -rf build/tests
mkdir -p build/tests
compile build/tests "$classpath" tests/*Test.kt
for test in tests/*Test.kt; do
  java -cp "$classpath:build/tests" "de.therightstuff.monostrip.$(basename "$test" .kt)"
done