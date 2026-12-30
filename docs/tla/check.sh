#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build/tla
jar="$PWD/build/tla/tla2tools.jar"
if [[ ! -s "$jar" ]]; then
  curl -fsSL --retry 3 https://github.com/tlaplus/tlaplus/releases/download/v1.8.0/tla2tools.jar -o "$jar"
fi
echo "660e7b331afbf57249801377f8352d12d953c838bf94e1dedd6b4c42bc6766c8  $jar" | shasum -a 256 -c -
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
exec ./gradlew replayLockPolicy
