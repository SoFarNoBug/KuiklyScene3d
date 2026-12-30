#!/bin/sh
set -e

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT_DIR"

echo "========================================"
echo "KuiklyScene3d Ohos shared build"
echo "========================================"

SDK_HOME="${DEVECO_SDK_HOME:-/Applications/DevEco-Studio.app/Contents/sdk}"
if [ -d "$SDK_HOME/default/openharmony" ]; then
  OHOS_SDK_HOME="$SDK_HOME/default/openharmony"
elif [ -d "$SDK_HOME/openharmony" ]; then
  OHOS_SDK_HOME="$SDK_HOME/openharmony"
else
  echo "[Error] OpenHarmony SDK not under $SDK_HOME"
  echo "Set DEVECO_SDK_HOME or install DevEco Studio."
  exit 1
fi
export OHOS_SDK_HOME
export DEVECO_SDK_HOME="${DEVECO_SDK_HOME:-$SDK_HOME}"
echo "OHOS_SDK_HOME=$OHOS_SDK_HOME"

export KUIKLY_AGP_VERSION=7.4.2
export KUIKLY_KOTLIN_VERSION=2.0.21-KBA-010

SO_DST="ohosApp/entry/libs/arm64-v8a"
mkdir -p "$SO_DST"

WGPU_SO_SRC="../kmp-wgpu/kmp-wgpu-native/dist/ohos/libkmp_wgpu_native.so"
if [ -f "$WGPU_SO_SRC" ]; then
  cp -f "$WGPU_SO_SRC" "$SO_DST/"
  echo "copied libkmp_wgpu_native.so -> $SO_DST"
else
  echo "[Warn] missing $WGPU_SO_SRC — link may fail without -lkmp_wgpu_native"
fi

DRACO_SO_SRC="../kmp-draco/kmp-draco-native/dist/ohos/arm64-v8a/libkmp_draco_native.so"
if [ -f "$DRACO_SO_SRC" ]; then
  cp -f "$DRACO_SO_SRC" "$SO_DST/"
  echo "copied libkmp_draco_native.so -> $SO_DST"
else
  echo "[Warn] missing $DRACO_SO_SRC — link may fail without -lkmp_draco_native"
fi

echo "[1/2] linkSharedDebugSharedOhosArm64..."
./gradlew -c settings.ohos.gradle.kts :scene3dDemo:linkSharedDebugSharedOhosArm64 --stacktrace

SO_SRC="scene3dDemo/build/bin/ohosArm64/sharedDebugShared/libshared.so"
HDR_SRC="scene3dDemo/build/bin/ohosArm64/sharedDebugShared/libshared_api.h"
HDR_DST="ohosApp/entry/src/main/cpp"

if [ ! -f "$SO_SRC" ]; then
  echo "[Error] missing $SO_SRC"
  exit 1
fi

mkdir -p "$SO_DST"
cp -f "$SO_SRC" "$SO_DST/"
cp -f "$HDR_SRC" "$HDR_DST/"

echo "[2/2] copied libshared.so + libshared_api.h"
echo "Done. Next: DevEco open ohosApp, sync ohpm (libscene3d_xc), build HAP."
