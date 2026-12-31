# KuiklyScene3d（kuikly_scene_3d）

> **在 Kuikly 里放一块真 3D 画布。**
> [kmp-scene-3d](../kmp-scene-3d) 的 Kuikly UI 层：一行 Compose `Scene3dSurface`（或声明式节点）把 PBR 引擎挂到 **Android / iOS / HarmonyOS / H5** 四端原生 GPU 画布上，内置查看器手势、拾取、glTF 加载与性能回传。

```kotlin
Scene3dSurface(
    scene = scene, camera = camera,   // Scene / Camera / 材质 / 灯全部用 kmp-scene-3d API
    modifier = Modifier.fillMaxSize(),
    playing = true,
    gesturesEnabled = true,           // 单指轨道 / 双指捏合 / 双指平移（默认开）
    onReady = { /* 首帧就绪 */ },
    onError = { code, message -> /* CREATE_FAILED / RENDER_FAILED / MODEL_LOAD_FAILED … */ },
    onPerf = { sample -> /* fps / frameMs / drawCalls / gpuMs */ },
    onPick = { nodeName, distance, x, y, z -> /* 短触拾取 */ },
)
```

## 为什么用它

- 🎯 **Kuikly 原生体验**：Compose `Scene3dSurface` + 同款声明式节点 DSL，原生 View 名固定 `KRScene3dSurface`，四端一套业务代码。
- ⚡ **真 3D 渲染**：底层走 [kmp-scene-3d](../kmp-scene-3d)（PBR 材质、灯/影/IBL、蒙皮动画、HDR 后处理、离屏回读），GPU 细节由引擎经 [kmp-wgpu](https://github.com/SoFarNoBug/kmp-wgpu) 处理；本库**零直接 wgpu 依赖**。
- 🖐️ **开箱即用的查看器**：单指轨道、双指捏合缩放、双指平移、短触 `onPick`、`gesturesEnabled` 一键关；大模型按初始距离自动抬高相机上限。
- 📦 **一等 glTF 加载**：`Scene3dGltf.loadInto` / `loadIntoAsync`（Draco、切线生成、KTX2、蒙皮）；H5 还能直接传 `modelAssetPath` 让宿主 fetch 真模。
- 📊 **可观测 + 诚实报错**：`onPerf` 透传引擎每窗采样（`gpuMs` 无 Query 时诚实 `NaN`）；显式失败默认在画布上叠大红字，同时回调 `onError(code, message)`。
- 🧩 **宿主可控**：平台 vsync 覆盖引擎 `FramePump`；失败显式 `CREATE_FAILED` / `RENDER_FAILED` / `MODEL_LOAD_FAILED` / `BRIDGE_DECODE_FAILED`，不静默黑屏。

## 支持平台

| 平台 | 呈现方式 | 状态 |
|---|---|---|
| **Android** | `SurfaceView` + Choreographer 帧泵（引擎后端 Vulkan / 旧 Exynos GL） | ✅ 0.2 视觉确认；2026-12-31 真机冒烟（SM-A505F 首页 PBR 立方体） |
| **iOS** | `CAMetalLayer` + `CADisplayLink` + Swift `KRScene3dSurface`（Metal） | ✅ 模拟器视觉确认；2026-12-31 iPhone Duo 模拟器冒烟；物理真机待测 |
| **HarmonyOS** | `XComponent` + `libscene3d_xc` + ArkTS `KRScene3dSurface`（GLES） | ✅ 真机视觉确认；2026-12-31 Mate 60 Pro 冒烟 |
| **Web / H5** | `HTMLCanvasElement` + 0.9 wasm（WebGPU 优先 / WebGL2 兜底） | ✅ `npm run h5-smoke` 4/4 页 ALL PASS（含真模 Tokyo） |

实际图形 API 由引擎 → `kmp-wgpu` 运行时决定。0.5 各能力逐项真机勾选以 [docs/device-check-list.md](docs/device-check-list.md) 为准（冒烟绿 ≠ 人手勾选表已勾）。

## 能做什么

| 分类 | 能力 |
|---|---|
| Kuikly 入口 | Compose `Scene3dSurface(...)`（`@Composable`）；声明式 `ViewContainer.Scene3dSurface { ... }` + `Scene3dSurfaceView`/`Attr`/`Event`；三端桥 `KRScene3dSurface` 同名注册 |
| 内容绑定 | `Scene3dContentRegistry` 把 common 侧 `Scene`/`PerspectiveCamera` 按 `contentId` 桥到原生 View；一 View 一 `Engine` |
| 事件 | `onReady`、`onError(code, message)`、`onPerf(FramePerfSample)`、`onPick(nodeName, distance, x, y, z)` |
| 查看器手势 | 单指轨道、双指捏合缩放、双指平移；H5 鼠标拖拽/滚轮；`gesturesEnabled` 可关；与短触拾取区分 |
| glTF | `Scene3dGltf.loadInto(scene, bytes, options)`（同步）/ `loadIntoAsync`（后台线程）；H5 `modelAssetPath` 宿主 fetch + Draco |
| 错误面板 | `errorReport = code to message` 同堆注入；原生 `onError` 与业务错误共用红色 banner；`onError` 可接管 |
| H5 特性 | `bridgeSceneJson` 跨堆场景快照、`modelAsset` 真模路径、`spinPhasePerIndex`/`spinSpeed` 自转、`window.__kmpWgpu` 0.9 契约 |
| Demo 页 | `home` · `models`（SittingBox / LittlestTokyo）· `lights` · `ibl` · `perf`（S0 / S1_9 / S1_36） |

## 分层

```text
你的 Kuikly 页面 / Compose UI（Scene、Camera、材质、业务交互）
    │  Scene3dSurface / Scene3dSurfaceView / Scene3dGltf / onPick / onPerf
    ▼
KuiklyScene3dCore   ← 本仓：UI 桥、手势、内容注册、错误 banner
    │  EngineSurfaces.create(...) + FramePump + Engine
    ▼
kmp-scene-3d        ← 引擎核（Scene / Renderer / PBR / 阴影 / 后处理）
    │  implementation（UI 层不直接依赖 wgpu）
    ▼
kmp-wgpu            ← GPU 原语底座
```

## 文档地图

| 你是 | 看哪里 |
|---|---|
| 路人 / 想了解这是什么 | 本 README |
| 想接入 Kuikly 页面（或宿主编码 AI） | **[docs/guide.md](docs/guide.md)**：依赖、四端注册、Compose/声明式 API、事件与错误码、手势/拾取、glTF、H5 宿主契约 |
| 维护本仓、起服/编译/H5 冒烟/发版 | [CONTRIBUTING.md](CONTRIBUTING.md)（开发者文档） · [AGENTS.md](AGENTS.md)（AI 规则） |
| 各端起服与排障 | [docs/specs/kuikly-dev-*/runbook.md](docs/specs/)（Android / H5 / iOS / Ohos） |
| 术语 / 决策 / 门禁 / 变更 | [CONTEXT.md](CONTEXT.md) · [docs/adr/0003](docs/adr/0003-complete-viewer-ui-0.5.md) · [docs/device-check-list.md](docs/device-check-list.md) · [CHANGELOG.md](CHANGELOG.md) |
| 引擎 / GPU 底座 | [kmp-scene-3d](https://github.com/SoFarNoBug/kmp-scene-3d) · [kmp-wgpu](https://github.com/SoFarNoBug/kmp-wgpu) |

## 包与版本

| | |
|---|---|
| Maven | `io.github.sofarnobug:kuikly-scene-3d`（单包，可发布；仓内 `MAVEN_VERSION` 见 `gradle.properties`） |
| 模块 | `:KuiklyScene3dCore`（可发布）· `:scene3dDemo`（狗粮页）· `androidApp` / `iosApp` / `ohosApp` / `h5App` 四端壳 |
| 包名 | `com.jlj.kuiklyscene3d` · Demo `com.jlj.kuiklyscene3dui` |
| 状态 | 目标 0.5 完整查看器（[ADR 0003](docs/adr/0003-complete-viewer-ui-0.5.md)）；0.4 主实现已落地；分支 `feat/wgpu-0.9-webgpu-idl` 已推 origin，未发渠道 |
| 依赖 | 公开面依赖 Kuikly + 引擎 `kmp-scene-3d`；glTF 经 `kmp-scene-3d-gltf`；**不**直接依赖 `kmp-wgpu*` |
| License | 随引擎/仓库约定 |
