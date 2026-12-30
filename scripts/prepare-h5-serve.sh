#!/usr/bin/env bash
# webpack 会清空 developmentExecutable，需在每次 :h5App:jsBrowserDevelopmentWebpack 后补齐静态资源。
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/h5App/build/kotlin-webpack/js/developmentExecutable"
RES="$ROOT/h5App/src/jsMain/resources"
PROC="$ROOT/h5App/build/processedResources/js/main"

mkdir -p "$DEST/assets/models"
cp -f "$RES/index.html" "$DEST/"

copy_dir() {
  local name="$1"
  # 优先 src/jsMain/resources（SoT），再回退 processedResources
  local from=""
  if [[ -d "$RES/$name" ]]; then
    from="$RES/$name"
  elif [[ -d "$PROC/$name" ]]; then
    from="$PROC/$name"
  else
    echo "warn: missing $name" >&2
    return 0
  fi
  rm -rf "$DEST/$name"
  cp -R "$from" "$DEST/"
  # 同步到 processedResources，避免下次 Gradle 覆盖旧副本
  if [[ -d "$PROC" ]]; then
    rm -rf "$PROC/$name"
    mkdir -p "$PROC"
    cp -R "$from" "$PROC/"
  fi
}

copy_dir kmp-wgpu-native
copy_dir kmp-draco-native

cp -f "$ROOT/scene3dDemo/src/commonMain/assets/models/"*.glb "$DEST/assets/models/" 2>/dev/null || true
echo "prepared $DEST"
head -1 "$DEST/kmp-draco-native/kmp_draco_native.js" 2>/dev/null || true
ls -la "$DEST" "$DEST/kmp-wgpu-native" "$DEST/kmp-draco-native" "$DEST/assets/models" 2>/dev/null | head -50
