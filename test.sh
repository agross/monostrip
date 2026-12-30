#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
export PATH="$JAVA_HOME/bin:$PATH"
./build.sh
source ./kotlin.sh
classpath="build/classes:$stdlib:${ANDROID_HOME:-$PWD/.sdk}/platforms/android-35/android.jar"
mkdir -p build/tests
javac --release 17 -cp "$classpath" -d build/tests tests/*Test.java
for test in tests/*Test.java; do
  java -cp "$classpath:build/tests" "de.therightstuff.monostrip.$(basename "$test" .java)"
done
