#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
export PATH="$JAVA_HOME/bin:$PATH"
source ./android.sh
mkdir -p build/classes build/dex "$libs"
for name in aidl shared api provider; do
  lib="$libs/$name"
  if [[ ! -s "$lib.jar" || ! -s "$lib.aar" ]]; then
    curl -fsSL "https://repo.maven.apache.org/maven2/dev/rikka/shizuku/$name/${SHIZUKU_VERSION}/$name-${SHIZUKU_VERSION}.aar" -o "$lib.aar"
    unzip -p "$lib.aar" classes.jar > "$lib.jar"
  fi
done
rm -f build/dex/classes*.dex build/base.apk
find build/classes -name '*.class' -delete
"$bt/aapt2" compile --dir res -o build/res.zip
manifest=AndroidManifest.xml
if [[ -n "${RELEASE_RUN:-}" ]]; then
  [[ "$RELEASE_RUN" =~ ^[1-9][0-9]*$ ]] || exit 1
  manifest=build/AndroidManifest.xml
  sed -E "s/android:versionCode=\"[0-9]+\"/android:versionCode=\"$((1000 + RELEASE_RUN))\"/; s/android:versionName=\"[^\"]+\"/android:versionName=\"0.$RELEASE_RUN.0\"/" AndroidManifest.xml > "$manifest"
fi
"$bt/aapt2" link --java build/generated --proguard build/manifest.pro -I "$jarpath" --manifest "$manifest" -o build/base.apk build/res.zip
source ./kotlin.sh
classpath="$jarpath"
for lib in "$libs"/*.jar; do classpath+=":$lib"; done
resources=build/generated/de/therightstuff/monostrip/R.java
compile build/classes "$classpath" "$resources" src/de/therightstuff/monostrip/*.kt
javac --release 17 -d build/classes "$resources"
# Build Tools 35 ships R8 in the D8 jar. Apply the AAR consumer rules too.
for aar in "$libs"/*.aar; do
  unzip -p "$aar" proguard.txt
  echo
done > build/shizuku.pro
java -cp "$bt/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 33 \
  --lib "$jarpath" --lib "$kotlin"/lib/annotations-*.jar \
  --pg-conf r8.pro --pg-conf build/manifest.pro --pg-conf build/shizuku.pro \
  --output build/dex "$stdlib" "$libs"/*.jar build/classes/de/therightstuff/monostrip/*.class
(cd build/dex && zip -q ../base.apk classes.dex)
"$bt/zipalign" -f -p 4 build/base.apk build/aligned.apk
if [[ ! -f debug.jks ]]; then
 keytool -genkeypair -keystore debug.jks -alias debug -keyalg RSA -validity 3650 -storepass android -keypass android -dname "CN=MonoStrip Debug"
fi
"$bt/apksigner" sign --ks debug.jks --ks-pass pass:android --out MonoStrip.apk build/aligned.apk
"$bt/apksigner" verify MonoStrip.apk
