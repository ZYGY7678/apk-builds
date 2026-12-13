#!/bin/bash
# Best-effort: rebuild sherpa-onnx JNI for armeabi-v7a with minSdk 19.
# Needs NDK r25c (last NDK that supports API 19) and cmake. Android 4.4 = API 19.
#   export ANDROID_NDK=/path/to/android-ndk-r25c
set -ex
: "${ANDROID_NDK:?set ANDROID_NDK to NDK r25c}"
V=v2.0.1
[ -d sherpa-onnx ] || git clone --depth 1 --branch $V https://github.com/k2-fsa/sherpa-onnx
cd sherpa-onnx
# Step 1: patch the official script from android-21 to android-19
sed 's/android-21/android-19/' build-android-armv7-eabi.sh > build-android-armv7-api19.sh
chmod +x build-android-armv7-api19.sh
SHERPA_ONNX_ENABLE_TTS=OFF SHERPA_ONNX_ENABLE_SPEAKER_DIARIZATION=OFF ./build-android-armv7-api19.sh
# Step 2: copy results
OUT=../app/src/main/jniLibs/armeabi-v7a
mkdir -p $OUT
cp build-android-armv7-eabi/install/lib/*.so $OUT/
echo
echo "NOTE: the downloaded libonnxruntime.so is built for API 21+. If the app still fails to load"
echo "on 4.4 (UnsatisfiedLinkError / cannot locate symbol), onnxruntime itself must be built with"
echo "  ./build.sh --android --android_api 19 --android_abi armeabi-v7a --android_ndk_path \$ANDROID_NDK ..."
echo "and pointed at via SHERPA_ONNXRUNTIME_LIB_DIR / SHERPA_ONNXRUNTIME_INCLUDE_DIR."