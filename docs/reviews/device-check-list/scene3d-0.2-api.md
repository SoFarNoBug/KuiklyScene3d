# 真机可执行档 · scene3d-0.2-api

对齐 Plan 0.2 公开面收口；视觉勾选写入 [`../../device-check-list.md`](../../device-check-list.md) 的 **0.2 表**。

## 前置

- 本地 `includeBuild`：`../kmp-wgpu` + `../kmp-scene-3d`（0.2 tip）
- Android：`./gradlew :androidApp:assembleDebug` 已通过则可装 APK
- H5：`./gradlew :h5App:jsBrowserDevelopmentWebpack` + 静态服（既有 `static_server` / 8080）
- iOS：Xcode 开 `iosApp`，Duo/真机
- Ohos：`./ohos_build.sh` 已 link；DevEco 开 `ohosApp`，ohpm sync，`libscene3d_xc` + `libkmp_wgpu_native.so`

## 步骤

| # | 端 | 类型 | 内容 | 预期 |
|---|---|---|---|---|
| 1 | Android | 视觉 | 装 Debug APK，进 home 狗粮页 | 暗底 + ≥1 立方体；持续 yaw 旋转；无 CREATE/RENDER 红错 |
| 2 | H5 | 视觉 | 浏览器开狗粮页 | 同上；`__scene3dDiag` 有 `render-ok` 或等价；**旋转必须持续**（分堆/同堆都要转） |
| 3 | iOS | 视觉 | Duo 或真机 | 三立方 + yaw；Swift 侧 tick 不刷 lastTickError |
| 4 | Ohos | 视觉 | HAP 真机 | 立方体 + 旋转；bridge create≠0 |

类型合法值：视觉 | 日志 | 交互（本表以视觉为主）。

## 覆盖对照

| Plan / ADR 验收点 | 步骤 |
|---|---|
| EngineSurface Present | 1–4 |
| UI 零直接 wgpu（行为） | 1–4 能画即间接证明 |
| FramePump / playing | 1–4 旋转持续；可选 pause Attr |
| Demo 侧旋转 | 1–4；**H5 分堆为审查 P0 回归点** |

## 记录

| 端 | 结果 | 备注 |
|---|---|---|
| Android | ☑ | SM-A505F；用户确认 OK（2026-12-29） |
| H5 | ☑ | `8080`+`8083`；用户确认 OK（旋转持续，2026-12-29） |
| iOS | ☑ | Duo 模拟器；用户确认 OK（2026-12-29） |
| Ohos | ☑ | `2LQ0223A27000225`；用户确认 OK（2026-12-29）；黑屏根因 DeviceCaps tex2d=0 已修 |
