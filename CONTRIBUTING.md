# 开发者文档 · KuiklyScene3d（维护者 / 编码与构建 AI）

给**维护 / 共建本仓**的人（改 UI 桥、改四端原生壳、起服、跑 H5 冒烟、发版的人与 AI）。
不是维护者？想在自己的 Kuikly 页面里用 → [docs/guide.md](docs/guide.md)；路人 → [README.md](README.md)；术语 → [CONTEXT.md](CONTEXT.md)。

## 1. 架构一眼看懂

```text
Kuikly 页面（Compose / Declarative DSL）
   │  Scene3dSurface / Scene3dSurfaceView（contentId + playing + gestures + events）
   ▼
KuiklyScene3dCore（common）
   ├─ Scene3dContentRegistry：Scene / PerspectiveCamera → contentId（同堆共享引用）
   ├─ Scene3dBridgeCodec：H5 跨堆快照（相机 / ambient / 灯 / 节点 AABB）
   ├─ Scene3dGltf：loadInto / loadIntoAsync（→ IrGltfLoader）
   └─ Scene3dSurface（Compose 包装 + 大红字错误 banner + 事件透传）
   │  平台 View actual（一个 View 对应一个 Engine；覆盖 FramePump）
   ├─ Android：KRScene3dSurfaceView（SurfaceView + ChoreographerFramePump + OrbitController）
   ├─ H5：KRScene3dSurfaceView（HTMLCanvasElement + IntervalFramePump + __kmpWgpu / modelAsset）
   ├─ iOS：Scene3dWgpuIosBridge ← Swift KRScene3dSurface（CAMetalLayer + CADisplayLink）
   └─ Ohos：Scene3dWgpuOhosBridge ← ArkTS KRScene3dSurface + libscene3d_xc.so（C++ XComponent）
   ▼
kmp-scene-3d（Engine / EngineSurfaces / FramePump）→ kmp-wgpu（GPU 原语）
```

边界与要点：

- **Core 零直接 `kmp-wgpu*` 依赖**：Present 只经 `kmp-scene-3d` 的 `EngineSurfaces`；GPU 底座的版本/产物变化由上游 `kmp-wgpu` 负责。
- **一 View 一 Engine**：Surface 创建时建 Engine，尺寸变调 `engine.resize`，每帧 `tick`，销毁时 `engine.destroy()`；不跨页面复用 View。
- **错误 SoT**：原生 `onError`（`CREATE_FAILED` / `RENDER_FAILED` / `MODEL_LOAD_FAILED` / `BRIDGE_DECODE_FAILED`，鸿蒙壳另有 `BLOCKED`）+ Compose 的 `errorReport` 都汇入顶部红字 banner；不要只写 HUD 或静默吞错。
- **H5 分堆**：同堆端直接共享 `Scene` 对象；H5 通过 `bridgeSceneJson` 传快照（网格近似 cuboid），真实模型走 `modelAsset` 宿主 fetch（`Scene3dH5GltfImages` 预解码 + `IrGltfLoader`），自转用 `SceneSpinYAnimator`。
- **手势优先级**：单指拖轨道 / 双指捏合 / 双指平移 / 短触 `onPick`（拖动优先于点击）；iOS/Ohos 用 `Scene3dOrbitSession`，Android/H5 同语义；`gesturesEnabled` 可关。

## 2. 仓库布局

```text
KuiklyScene3d/
├── KuiklyScene3dCore/     # 可发布 UI 层（common + android/ios/ohosArm64/js actual）
├── scene3dDemo/           # Demo 页 home / models / lights / ibl / perf（common）
├── androidApp/            # 壳：KuiklyRenderActivity / jniLibs（libkmp_wgpu_native.so）
├── iosApp/                # 壳：Swift KRScene3dSurface（MetalHostView + CADisplayLink）
├── ohosApp/               # 壳：ArkTS KRScene3dSurface + libscene3d_xc（C++）+ libs
├── h5App/                 # 壳：index.html（window.__kmpWgpu 0.9 契约）+ wasm 资源 + webpack
├── static_server/         # H5 8083 业务包静态服
├── scripts/               # prepare-h5-serve.sh · h5-smoke.mjs
├── docs/                  # guide（接入）· specs/kuikly-dev-*-runbook（各端起服）· adr · reviews · device-check-list
├── CONTRIBUTING.md        # 本文件（开发者文档）
└── AGENTS.md              # 维护者 AI 路由 + 硬规则
```

旁路：`settings.gradle.kts` → `../kmp-wgpu` + `../kmp-scene-3d` + `../kmp-draco`（本地 `includeBuild`；宿主需 AGP/Gradle 8.13、JDK 17）。引擎核细节与编译门见 [kmp-scene-3d/CONTRIBUTING.md](../kmp-scene-3d/CONTRIBUTING.md)。

## 3. 编译门（改源码必过）

| 改了什么 | 必跑 |
|---|---|
| 任何 Kotlin 源码（Core / Demo / 壳） | `./gradlew :KuiklyScene3dCore:compileDebugKotlinAndroid :KuiklyScene3dCore:compileKotlinIosSimulatorArm64 :KuiklyScene3dCore:compileKotlinJs :scene3dDemo:compileDebugKotlinAndroid :scene3dDemo:compileKotlinIosSimulatorArm64 :scene3dDemo:compileKotlinJs --console=plain`（或直接打 `:androidApp:assembleDebug` + iOS framework link + H5 webpack） |
| Android 壳 / UI | `./gradlew :androidApp:assembleDebug`（或 `:androidApp:installDebug`） |
| iOS 框架/壳 | `./gradlew :scene3dDemo:linkPodDebugFrameworkIosSimulatorArm64` → Xcode 打开 `iosApp/iosApp.xcworkspace`（或 `xcodebuild`） |
| H5 | `./gradlew :scene3dDemo:packLocalJSBundleDebug` + `./gradlew :h5App:jsBrowserDevelopmentWebpack` + `bash scripts/prepare-h5-serve.sh` |
| 鸿蒙 | `./ohos_build.sh`（产出 `libshared.so`，并拷 `libkmp_wgpu_native.so`；签名配置后 `ohosApp/` 打 HAP） |
| 上游 `kmp-wgpu` 原生库更新 | 同步 `h5App/src/jsMain/resources/kmp-wgpu-native/` wasm、`androidApp/src/main/jniLibs/arm64-v8a/libkmp_wgpu_native.so`、`ohosApp/entry/libs/arm64-v8a/libkmp_wgpu_native.so`（ohos libs 被 `.gitignore` 忽略，需手动拷） |
| 只改文档 | 无需编译；可记录 `compile-verify-stamp.mjs skip --reason "..."`（若走工作流留戳） |

## 4. 起服与四端运行

最短命令见 README 的 Demo 页；完整拓扑、全模式矩阵与排障见各端 runbook：

| 端 | runbook | 关键点 |
|---|---|---|
| 总入口 | 本文件 | H5 `npm run h5-smoke` 是工程门禁；绿 ≠ 真机表已勾 |
| Android | [docs/specs/kuikly-dev-android/runbook.md](docs/specs/kuikly-dev-android/runbook.md) | `installDebug` → `am start -n com.jlj.kuiklyscene3dui/.KuiklyRenderActivity`；adbd/设备序列按需 `-s` |
| H5 | [docs/specs/kuikly-dev-h5/runbook.md](docs/specs/kuikly-dev-h5/runbook.md) | 8080 宿主（`h5App` webpack 产物）+ 8083 业务包（`static_server/serve`）；`index.html` 先 `nativevue2.js` 再 `h5App.js`；webpack `output.js` 必须 IIFE |
| iOS | [docs/specs/kuikly-dev-ios/runbook.md](docs/specs/kuikly-dev-ios/runbook.md) | `linkPodDebugFrameworkIosSimulatorArm64` + `iosApp/iosApp.xcworkspace`；Swift 端参考 `iosApp/.../KRScene3dSurface.swift`；Xcode 的 "Copy Demo Models" 需把模型拷进 bundle |
| Ohos | [docs/specs/kuikly-dev-ohos/runbook.md](docs/specs/kuikly-dev-ohos/runbook.md) | `./ohos_build.sh` → `ohosApp`（ohpm sync `libscene3d_xc`）→ 自动签名 → `sh ohosApp/runOhosApp.sh`；`entry/libs/arm64-v8a/` 要齐 `libshared.so` / `libkmp_wgpu_native.so` / `libkmp_draco_native.so` |

H5 冒烟（全量 rebuild + Playwright 双 oracle，产物 `build/h5-smoke/`）：

```bash
npm install          # 首次
npm run h5-smoke     # 动 H5 Present / models·lights / 静态资源 / glTF·Draco 路径后须先绿再回报
H5_SMOKE_SKIP_BUILD=1 npm run h5-smoke   # 仅调试（先用新构建覆盖产物）
```

注意（环境坑）：如果 webpack 清理报 `[safe-delete] EISDIR`，删掉 `h5App/build/kotlin-webpack/js/developmentExecutable` 后重跑；Playwright 默认走系统 Chrome channel；`h5App` 的 `node_modules` 不在 PATH 时用 `/opt/homebrew/bin/node`/`PATH=/opt/homebrew/bin:$PATH`。

## 5. 验证与门禁

- 工程门禁：四端编译 + `npm run h5-smoke`（4/4 页：home / models-SittingBox / models-LittlestTokyo / lights）。
- 真机 / 模拟器冒烟：可临时在壳里执行 `com.jlj.kmp.wgpu.samples.SmokeRunner.runAll(canvasContext)`（打印 `WG_SMOKE` 行后还原宿主），并截图确认首页 PBR 立方体；结果登记 [docs/device-check-list.md](docs/device-check-list.md) 与上游 `kmp-wgpu/docs/device-check-list-0.9.md`。
- 最近一次（2026-12-31，kmp-wgpu 0.9 迁移）：Android 三星 SM-A505F、iPhone Duo 模拟器（物理真机未跑）、鸿蒙 Mate 60 Pro 均 10/10 PASS + 首页渲染可见；H5 `h5-smoke` ALL PASS。
- 0.5 逐项能力勾选（手势 / 拾取 / glTF / 蒙皮 / 光照）以 [docs/device-check-list.md](docs/device-check-list.md) 为准，不假勾。

## 6. 编码规则（硬约定）

1. Core 是正式 artifact；`KRScene3dSurface` 实现不进 Demo 私货。
2. 引擎图只在 `kmp-scene-3d`；本仓只做 Kuikly 接入（不重实现 Mesh/PBR/阴影/IBL）。
3. 公开 View 名固定 `KRScene3dSurface`（四端同名）。
4. **零直接 `kmp-wgpu*` 依赖**；Present 经 `EngineSurfaces` + 覆盖 `FramePump`；一 Surface 一 Engine。
5. 原生 Demo **禁止**用 `key(mode/model/load)` 拆 Surface（统一走 `surfaceRemountKey`；Android=Unit，H5 js 随状态变）；拆了会重建 Engine 导致黑屏。
6. 错误必须显式：`Scene3dSurface` 大红字（原生 `onError` + 同堆 `errorReport`）；Demo 加载失败用 `MODEL_LOAD_FAILED`，别只写 HUD。
7. 改身份 / 分层先改 `CONTEXT.md` + ADR，再改代码；新公开 API 同步 `docs/guide.md` + `CHANGELOG.md`。
8. 原生库 artifact 同步：改 `kmp-wgpu-native` 后 wasm/so 必须同时更新到 `h5App` / `androidApp` / `ohosApp` 对应目录（详见 §3 表）。

## 7. 发版

- Maven 坐标 `io.github.sofarnobug:kuikly-scene-3d`（单包，`publishToMavenCentral` 配置在 `KuiklyScene3dCore/build.gradle.kts`；版本取 `gradle.properties`）。
- 发版前：四端编译门 + `npm run h5-smoke` + 真机勾选（device-check-list）+ `CHANGELOG.md` 置顶条目 + 依赖版本匹配（`kmp-scene-3d` / `kmp-scene-3d-gltf` / `kmp-wgpu` 0.9 对应版本）。
- 本地消费方：`settings.gradle.kts` `includeBuild` 本仓 + `../kmp-scene-3d` + `../kmp-wgpu` + `../kmp-draco`；Ohos 用 `settings.ohos.gradle.kts` + KBA，coroutines `1.8.0-KBA-002`；签名仅 `-Psign=true` 时签。
- 当前分支 `feat/wgpu-0.9-webgpu-idl` 已推 origin，未发渠道包。

## 8. 相关文档

| 文档 | 用途 |
|---|---|
| [docs/guide.md](docs/guide.md) | 接入方 API 指南（Compose/声明式、事件、手势、glTF、H5、原生壳桥） |
| [CONTEXT.md](CONTEXT.md) | 术语与边界 |
| [AGENTS.md](AGENTS.md) | 维护者 AI 路由与硬规则 |
| [docs/adr/0003-complete-viewer-ui-0.5.md](docs/adr/0003-complete-viewer-ui-0.5.md) | 0.5 完整查看器目标 |
| [docs/device-check-list.md](docs/device-check-list.md) | 四端门禁记录 |
| [docs/specs/](docs/specs/) | 四端起服 runbook（Android / H5 / iOS / Ohos） |
| [CHANGELOG.md](CHANGELOG.md) | 变更与已落地条目 |
| 引擎 / 底座 | [kmp-scene-3d/CONTRIBUTING.md](../kmp-scene-3d/CONTRIBUTING.md) · [kmp-wgpu README](../kmp-wgpu/README.md) |
