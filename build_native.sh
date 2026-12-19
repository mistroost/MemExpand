#!/usr/bin/env bash
# 使用 Android NDK 重新编译 libfastfill.so（arm64-v8a / armeabi-v7a），并更新 base64 预编译文件。
# 用法: NDK=/path/to/android-ndk-r26b ./build_native.sh
set -euo pipefail
NDK="${NDK:?请设置 NDK 环境变量，例如 NDK=\$HOME/android-ndk-r26b}"
BASE="$NDK/toolchains/llvm/prebuilt/linux-x86_64"
SRC="app/src/main/cpp/fastfill.c"
export PATH="$BASE/bin:$PATH"
export LD_LIBRARY_PATH="$BASE/lib:$BASE/lib64${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
mkdir -p app/src/main/jniLibs/arm64-v8a app/src/main/jniLibs/armeabi-v7a app/src/main/cpp/prebuilt
"$BASE/bin/aarch64-linux-android26-clang" -shared -O2 -fPIC -o app/src/main/jniLibs/arm64-v8a/libfastfill.so "$SRC"
"$BASE/bin/armv7a-linux-androideabi26-clang" -shared -O2 -fPIC -o app/src/main/jniLibs/armeabi-v7a/libfastfill.so "$SRC"
base64 -w 76 app/src/main/jniLibs/arm64-v8a/libfastfill.so > app/src/main/cpp/prebuilt/arm64-v8a.b64
base64 -w 76 app/src/main/jniLibs/armeabi-v7a/libfastfill.so > app/src/main/cpp/prebuilt/armeabi-v7a.b64
echo "libfastfill.so rebuilt OK"