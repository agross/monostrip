#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p build/tla
jar="$PWD/build/tla/tla2tools.jar"
sha256=649f217632db06cd5ae2f6e4fc82a0ea0872e6471f7b6b59fe19a3e02db5abdf
verify_jar() {
  echo "$sha256  $1" | shasum -a 256 -c -
}
if [[ ! -s "$jar" ]] || ! verify_jar "$jar" >/dev/null 2>&1; then
  echo "Downloading TLA+ tools v1.8.0 (missing or mismatched cache)"
  download=$(mktemp "$jar.XXXXXX")
  trap 'rm -f "$download"' EXIT
  curl -fsSL --retry 3 https://github.com/tlaplus/tlaplus/releases/download/v1.8.0/tla2tools.jar -o "$download"
  verify_jar "$download"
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
