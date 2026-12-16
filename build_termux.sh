#!/data/data/com.termux/files/usr/bin/bash
set -e

SDK_DIR="$HOME/.android-sdk-termux"
ANDROID_JAR="$SDK_DIR/android-34.jar"
BUILD_DIR="./build_out"
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/gen" "$BUILD_DIR/obj" "$BUILD_DIR/apk"

echo "[1/4] Kaynaklar aapt2 ile derleniyor..."
aapt2 compile --dir res -o "$BUILD_DIR/res.zip"
aapt2 link -o "$BUILD_DIR/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml \
    --java "$BUILD_DIR/gen" \
    "$BUILD_DIR/res.zip"

echo "[2/4] Java kodlari ecj ile derleniyor..."
find src "$BUILD_DIR/gen" -name "*.java" > "$BUILD_DIR/sources.txt"
ecj -bootclasspath "$ANDROID_JAR" -classpath "$ANDROID_JAR" \
    -d "$BUILD_DIR/obj" @"$BUILD_DIR/sources.txt"

echo "[3/4] DEX olusturuluyor..."
dx --dex --output="$BUILD_DIR/apk/classes.dex" "$BUILD_DIR/obj"
(cd "$BUILD_DIR/apk" && aapt add ../unsigned.apk classes.dex)

echo "[4/4] APK imzalaniyor..."
if [ ! -f "$SDK_DIR/key.pk8" ] || [ ! -f "$SDK_DIR/cert.pem" ]; then
    openssl req -x509 -newkey rsa:2048 -nodes \
        -keyout "$SDK_DIR/key.pem" -out "$SDK_DIR/cert.pem" \
        -days 10000 -subj "/CN=DynamicIsland/O=Termux/C=TR"
    openssl pkcs8 -topk8 -outform DER \
        -in "$SDK_DIR/key.pem" -out "$SDK_DIR/key.pk8" -nocrypt
fi

apksigner sign --key "$SDK_DIR/key.pk8" --cert "$SDK_DIR/cert.pem" \
    --out "./DynamicIslandPro.apk" "$BUILD_DIR/unsigned.apk"

echo "✅ BASARILI: $(pwd)/DynamicIslandPro.apk"
