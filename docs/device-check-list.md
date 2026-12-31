# KuiklyScene3d · 真机勾选

起服 / 排障 / 全模式矩阵： [CONTRIBUTING.md](../CONTRIBUTING.md) · [Android runbook](specs/kuikly-dev-android/runbook.md) · [H5](specs/kuikly-dev-h5/runbook.md) · [iOS](specs/kuikly-dev-ios/runbook.md) · [Ohos](specs/kuikly-dev-ohos/runbook.md)。

## 0.1 历史（GpuSurface + UI 外泵 · 不 Central）

对齐当时 `kmp-wgpu` 0.7 + `renderToSurface(GpuSurface)`。**0.2 须四端重验**（下表勾选不自动继承）。

| 端 | 清屏 Present | 多立方体 depth+PBR | 旋转外泵 | 备注 |
|---|---|---|---|---|
| Android | ☑ | ☑ | ☑ | Vivo：0.1 路径曾通 |
| iOS | ☑ | ☑ | ☑ | Duo 模拟器：0.1 路径曾通 |
| Ohos | ☐ | ☐ | ☐ | 0.1 未勾；改走 0.2 |
| H5 | ☑ | ☑ | ☑ | 0.1 路径曾通（BGRA / Session fine） |

## 0.2（EngineSurface · UI 零 wgpu · FramePump）

对齐 scene **ADR 0004** / 本仓 **ADR 0002**。

**编译门禁（2026-12-29）**：Android `assembleDebug` ☑ · H5 webpack ☑ · Core `iosSimulatorArm64` ☑ · `./ohos_build.sh` link ☑。Core `debugCompileClasspath` 无直接 `kmp-wgpu*`（仅 `kmp-scene-3d`）；wgpu 仅 runtime 经引擎 implementation。

**视觉（2026-12-29 用户确认）**：四端均 ☑。

| 端 | 清屏 Present | 多立方体 depth+PBR | Engine 泵（可覆盖 vsync） | 备注 |
|---|---|---|---|---|
| Android | ☑ | ☑ | ☑ | SM-A505F：用户确认 OK |
| iOS | ☑ | ☑ | ☑ | Duo 模拟器：用户确认 OK |
| Ohos | ☑ | ☑ | ☑ | 真机 `2LQ0223A27000225`：用户确认 OK；曾黑屏因 DeviceCaps tex2d=0，已修 |
| H5 | ☑ | ☑ | ☑ | `8080`+`8083`：用户确认 OK（旋转持续） |

失败端标 **BLOCKED** + 原因，勿假装四端齐。

## 0.3 Perf（FramePerf · onPerf · ADR 0005）

对齐引擎 **0.3** / 本仓 `onPerf`。模拟器 fps 不作真机结论。

| 端 | 主页 HUD 有数 | 压测 S0→S1_36 drawCalls 上升 | 备注 |
|---|---|---|---|
| Android | ☐ | ☐ | |
| iOS | ☐ | ☐ | |
| Ohos | ☐ | ☐ | |
| H5 | ☐ | ☐ | |

## 0.4 Content-Complete（真 GLB · 点光 · ADR 0006）

对齐引擎 **0.4** / Demo `IrGltfLoader` + `GltfMinimalGlb` + `PointLight`。

**编译门禁（2026-12-29）**：引擎三包 Android+JS+iOS sim ☑ · Kuikly Core+Demo+`assembleDebug` ☑ · `./ohos_build.sh` link ☑（含 `libkmp_draco_native.so`）。

| 端 | GLB 可见 | 点光可见 | 备注 |
|---|---|---|---|
| Android | ☐ | ☐ | |
| iOS | ☐ | ☐ | |
| Ohos | ☐ | ☐ | |
| H5 | ☐ | ☐ | 人手勾；工程门禁另跑 `npm run h5-smoke`（见下），冒烟绿 ≠ 本表 ☑ |

### H5 冒烟怎么跑

```bash
npm install && npm run h5-smoke
# 产物：build/h5-smoke/summary.json + 各页截图
# 动 H5 Present / models·lights / 静态资源 / glTF·Draco 路径后须先绿再回报
```

## Ohos 狗粮步骤

1. `./ohos_build.sh`（产出 `ohosApp/entry/libs/arm64-v8a/libshared.so`，并确保同目录有 `libkmp_wgpu_native.so`）
2. DevEco 打开 `ohosApp`，ohpm sync（含 `libscene3d_xc.so`）
3. 自动签名后装 HAP；看 `onReady.backend` / 立方体旋转

## 发版清单（真机勾完后再打渠道）

- Maven `io.github.sofarnobug:kuikly-scene-3d:0.4.0`（0.1–0.3 历史）
- 依赖：`kmp-scene-3d` **0.4.x**（Core 不直接依赖 wgpu；Demo 可选 `kmp-scene-3d-gltf`）
- 消费方注册：`renderViewExport(KRScene3dSurface.VIEW_NAME, …)`
- 本地狗粮：`settings.gradle.kts` includeBuild `../kmp-wgpu` + `../kmp-scene-3d` + `../kmp-draco`；宿主 AGP/Gradle **8.13**
- Ohos：`settings.ohos.gradle.kts` + KBA；coroutines 用 `1.8.0-KBA-002`
- 签名：仅 `-Psign=true` 时签


## 2026-12-31 · kmp-wgpu 0.9 迁移记录

- 四端编译：Core Android / iOS sim / JS / 鸿蒙（`-c settings.ohos.gradle.kts`）全部通过
- H5：`window.__kmpWgpu` 已切到 0.9 wasm 契约（idlCall / idlCallAsync / idlCanvasCreate），wasm 产物已同步到 `h5App/src/jsMain/resources/kmp-wgpu-native/`；`npm run h5-smoke` ALL PASS 4/4 页
- Android 三星 SM-A505F 真机、鸿蒙 Mate 60 Pro 真机、iOS iPhone Duo 模拟器：`SmokeRunner.runAll(ctx)` 10/10 PASS（含原生画布 present）+ 首页 PBR 立方体渲染可见；iOS 物理真机未跑
- 真机/浏览器冒烟详细结果见 `kmp-wgpu/docs/device-check-list-0.9.md`（由 kmp-wgpu 侧统一登记）
- 顺带修复：`ohosApp/entry/src/main/cpp/types/libscene3d_xc/index.d.ts` 重复 `onPick` 参数（曾阻断 ArkTS 编译）
