# Sourced from the repository root. The compiler distribution includes its matching stdlib.
KOTLIN_TAG=v2.0.21
KOTLIN_SHA256=0352c0a45bd22f80f6b26e485cd04da8047baa5de54865281fb9f89a4a7bcf2a
KOTLIN_VERSION=${KOTLIN_TAG#v}
archive="kotlin-compiler-$KOTLIN_VERSION.zip"
mkdir -p .sdk
if [[ ! -s .sdk/$archive ]]; then
  curl -fsSL --retry 3 "https://github.com/JetBrains/kotlin/releases/download/$KOTLIN_TAG/$archive" -o ".sdk/$archive"
fi
echo "$KOTLIN_SHA256  .sdk/$archive" | shasum -a 256 -c -
kotlin="$PWD/.sdk/kotlin-$KOTLIN_VERSION/kotlinc"
unzip -qo ".sdk/$archive" -d "${kotlin%/*}"
stdlib="$kotlin/lib/kotlin-stdlib.jar"

compile() {
  local out=$1 cp=$2
  shift 2
  local java=() kt=() file
  for file in "$@"; do
    case "$file" in
      *.java) java+=("$file") ;;
      *.kt) kt+=("$file") ;;
    esac
  done
  if (( ${#kt[@]} )); then
    "$kotlin/bin/kotlinc" -jvm-target 17 -cp "$cp" -d "$out" "${kt[@]}" "${java[@]}"
  fi
  if (( ${#java[@]} )); then
    javac --release 17 -cp "$cp:$stdlib:$out" -d "$out" "${java[@]}"
  fi
}
