#!/usr/bin/env bash
# 无 Gradle 手动构建签名 APK（debug 签名）：aapt2 + javac + d8 + zipalign + apksigner。
# 用法：JAVA_HOME=/path/to/jdk17 ANDROID_SDK=/path/to/sdk ./build-apk.sh
# 也可在 Android Studio 里直接打开本工程构建。
set -euo pipefail
cd "$(dirname "$0")"

JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"
ANDROID_SDK="${ANDROID_SDK:-$HOME/workspace/tools/android-sdk}"
BUILD_TOOLS="$ANDROID_SDK/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_SDK/platforms/android-34/android.jar"
KEYSTORE="${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}"
OUT="dist/simulated-portfolio-v0.5.0-debug.apk"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

mkdir -p dist "$WORK/res" "$WORK/classes" "$WORK/dex"

echo "== 编译资源 =="
# 仓库里的 Manifest 不写 package（Android Studio/AGP 用 namespace），
# 手动 aapt2 构建时临时注入 package 属性。
sed 's|<manifest |<manifest package="com.gjh02439.simportfolio" |' \
    app/src/main/AndroidManifest.xml > "$WORK/AndroidManifest.xml"
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$WORK/res.zip"
"$BUILD_TOOLS/aapt2" link \
    -o "$WORK/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$WORK/AndroidManifest.xml" \
    --min-sdk-version 26 --target-sdk-version 34 \
    --version-code 8 --version-name 0.5.0 \
    "$WORK/res.zip"

echo "== 编译 Java =="
find app/src/main/java -name '*.java' > "$WORK/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
    -bootclasspath "$ANDROID_JAR" -d "$WORK/classes" @"$WORK/sources.txt" 2>/dev/null || \
"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 8 \
    -classpath "$ANDROID_JAR" -d "$WORK/classes" @"$WORK/sources.txt"

echo "== 转 dex =="
"$BUILD_TOOLS/d8" --min-api 26 --lib "$ANDROID_JAR" \
    --output "$WORK/dex" $(find "$WORK/classes" -name '*.class')

echo "== 打包对齐 =="
cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
(cd "$WORK/dex" && zip -q "$WORK/with-dex.apk" classes.dex)
"$BUILD_TOOLS/zipalign" -f 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"

echo "== 签名（debug 签名，仅供试用；正式发布请换自己的签名） =="
if [ ! -f "$KEYSTORE" ]; then
    mkdir -p "$(dirname "$KEYSTORE")"
    "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEYSTORE" \
        -storepass android -keypass android -alias androiddebugkey \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" \
    --ks-pass pass:android --key-pass pass:android \
    --out "$OUT" "$WORK/aligned.apk"

echo "== 验证 =="
"$BUILD_TOOLS/apksigner" verify --verbose "$OUT" | sed -n "1,5p"
"$BUILD_TOOLS/aapt2" dump badging "$OUT" | sed -n "1,5p"
ls -lh "$OUT"
echo "完成：$OUT"
