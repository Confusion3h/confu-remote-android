#!/usr/bin/env bash
# Builds Confu Remote preview with a local, non-production signing key.
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" || ! -f "$sdk/platforms/android-35/android.jar" ]]; then
  echo 'Set ANDROID_HOME to an Android SDK with platform android-35.' >&2
  exit 1
fi
platform="$sdk/platforms/android-35/android.jar"
tools="${ANDROID_BUILD_TOOLS:-$sdk/build-tools/35.0.0}"
if [[ ! -x "$tools/aapt2" && -x "$sdk/build-tools/android-15/aapt2" ]]; then
  tools="$sdk/build-tools/android-15"  # Layout of the official build-tools ZIP.
fi
for binary in aapt2 d8 zipalign apksigner; do
  [[ -x "$tools/$binary" ]] || { echo "Missing Android SDK tool: $tools/$binary" >&2; exit 1; }
done
install -d "${CONFU_ANDROID_BUILD_DIR:-$root/build}"
build="$(cd "${CONFU_ANDROID_BUILD_DIR:-$root/build}" && pwd)"
work="$(mktemp -d "$build/work.XXXXXX")"
trap 'rm -rf -- "$work"' EXIT
install -d "$work/gen" "$work/class" "$work/dex"
compile() {
  if [[ -n "${ECJ_JAR:-}" ]]; then
    java -jar "$ECJ_JAR" -1.8 -nowarn "$@"
  elif command -v javac >/dev/null; then
    javac --release 8 "$@"
  else
    echo 'Install a JDK with javac, or point ECJ_JAR to an Eclipse compiler jar.' >&2
    exit 1
  fi
}
"$tools/aapt2" compile --dir "$root/src/main/res" -o "$work/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest "$root/src/main/AndroidManifest.xml" \
  --java "$work/gen" -o "$work/base.apk" "$work/resources.zip"
mapfile -d '' -t javafiles < <(find "$root/src/main/java" "$work/gen" -type f -name '*.java' -print0)
compile -encoding UTF-8 -classpath "$platform" -d "$work/class" "${javafiles[@]}"
mapfile -d '' -t classfiles < <(find "$work/class" -type f -name '*.class' -print0)
"$tools/d8" --release --min-api 24 --lib "$platform" --output "$work/dex" "${classfiles[@]}"
(cd "$work/dex" && zip -q "$work/base.apk" classes.dex)
"$tools/zipalign" -f -p 4 "$work/base.apk" "$work/aligned.apk"
keystore="$build/preview-signing.jks"
if [[ ! -f "$keystore" ]]; then
  umask 077
  keytool -genkeypair -noprompt -storetype JKS -keystore "$keystore" -storepass android \
    -keypass android -alias AndroidDebugKey -keyalg RSA -keysize 2048 -validity 3650 \
    -dname 'CN=Android Debug,O=Confu Preview,C=IT'
fi
artifact="$build/Confu-Remote-Android-preview.apk"
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias AndroidDebugKey --ks-pass pass:android \
  --key-pass pass:android --out "$artifact" "$work/aligned.apk"
"$tools/zipalign" -c -p 4 "$artifact"
"$tools/apksigner" verify --verbose --print-certs "$artifact"
printf '\nAPK preview: %s\n' "$artifact"
