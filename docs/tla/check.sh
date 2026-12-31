#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build/tla
jar="$PWD/build/tla/tla2tools.jar"
if [[ ! -s "$jar" ]]; then
  echo "Downloading TLA+ tools v1.8.0"
  download=$(mktemp "$jar.XXXXXX")
  trap 'rm -f "$download"' EXIT
  curl -fsSL --retry 3 https://github.com/tlaplus/tlaplus/releases/download/v1.8.0/tla2tools.jar -o "$download"
  mv "$download" "$jar"
fi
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
