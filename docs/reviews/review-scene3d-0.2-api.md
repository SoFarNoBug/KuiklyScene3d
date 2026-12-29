# Review · scene3d-0.2-api

- 依据：Plan `scene3d_0.2_api_ca543b01` + ADR 0004 / 本仓 ADR 0002
- 范围：`kmp-scene-3d` 0.2 公开面 + `KuiklyScene3dCore` 四端 Present + Demo yaw 外移
- 结论：**四端视觉已过**（Android / iOS / Ohos / H5 · 2026-12-29）

## P0

### P0-silent-fail · H5 分堆路径下 Demo 旋转静默失效 — ✅ 已修

- 证据（原）：
  - Demo yaw 只改 Compose 侧 `scene.nodes`
  - js `applyBridgeIfNeeded` Registry 已有 id 则直接 return，不再 decode/put
- 处置（已落）：
  1. bridge json **变更时强制 re-put**
  2. 分堆（`_contentFromBridge`）时 **View 内本地 yaw**（泵 `beforeFrame`）
  3. 同堆仍优先 Compose 已 register 的同一 Scene 引用
- 验证：`:KuiklyScene3dCore:compileKotlinJs` 通过；真机转否见 device-check

## P1

### P1-device-verify · 0.2 四端 Present 视觉 — ✅ 已关

- Android ☑ SM-A505F · iOS ☑ Duo · Ohos ☑ `2LQ0223A27000225` · H5 ☑ `8080`+`8083`（2026-12-29 用户确认）
- 可执行档 → [`device-check-list/scene3d-0.2-api.md`](device-check-list/scene3d-0.2-api.md)
- Ohos 曾黑屏：`maxTextureDimension2D limit=0` 误拒 depth；`kmp-wgpu-native` DeviceCaps 已抬底/跳过伪 0

### P1-concurrency · Android 泵与销毁竞态 / 暂停仍 schedule — ✅ 已修

- 处置（已落）：
  - `!isActive` 不再 `schedule()`，等 `start()` 再拉起
  - `onDetachedFromWindow`：先 `destroyEngine()` 再 `quitSafely()`
- 验证：`:KuiklyScene3dCore:compileDebugKotlinAndroid` 通过

### P1-plan-soft-drift · Present 失败不再上抛 onError — ✅ 已修

- 处置（已落）：
  - `Engine.onRenderError`（`runCatching` 失败回调）
  - Android / H5 → `fireError("RENDER_FAILED", …)`
  - iOS / Ohos → `lastTickError`（iOS Swift 已读；Ohos Kotlin 已暴露，C ABI 扩导出另波）
- 验证：引擎 + Core Android/JS 编译通过

## P2

### P2-offscreen-empty-bytes — ✅ 已注明

- `Engine.renderOffscreen` KDoc + CHANGELOG：MVP 不 readback，`rgbaBytes` 空；勿当可读像素 API

### P2-bridge-encode-every-recompose — ✅ 已修

- Demo `yawRad` 改为 `LaunchedEffect` 内普通 `var`，不再每帧 Compose state → 不再每帧重编码 `bridgeJson`

## 真机

见可执行档；代码审不了：四端立方体可见性、yaw 是否转、BGRA/Metal/Ohos Present。

## 规范候选观察

无。

## 待补桶

无。
