# KuiklyScene3d

**kmp-scene-3d 在 Kuikly 平台上的 UI 层实现**（可发布库）：用 Kuikly DSL / Compose DSL 把引擎接到四端 View。
引擎还可有其它 UI 层（各端原生、Compose Multiplatform 等）；本仓只负责 Kuikly 这一条。

**产品名：** `kuikly_scene_3d`  
**Maven：** `io.github.sofarnobug:kuikly-scene-3d`  
**版本：** `0.1.x` 历史；**`0.2`** [ADR 0002](docs/adr/0002-kuikly-ui-layer-zero-wgpu-0.2.md)；**`0.3`** `onPerf`（引擎 ADR 0005）；**`0.4`** 同波引擎 Content-Complete（真 glb / 贴图法线 / 点光；引擎 [ADR 0006](../../kmp-scene-3d/docs/adr/0006-content-complete-0.4.md)）。版本板：引擎 [roadmap](../../kmp-scene-3d/docs/roadmap.md)。

## Language

**KuiklyScene3d / kuikly-scene-3d**：
    `kmp-scene-3d` 的 **Kuikly UI 层**：Compose `Scene3dSurface` + 四端 `KRScene3dSurface`；**一个 Surface 对应一个 Engine**（随 View 创建/销毁）；建面交给 `EngineSurfaces`；用平台 vsync **覆盖**默认 FramePump；业务经本层挂 Scene/Camera。
_Avoid_：UI 框架（那是 Kuikly 本体）；第二套引擎；在 Demo 另起私有 View 名；自称唯一 UI 宿主；进程单例 Engine

**UI 层（相对引擎）**：
    引擎之上的宿主壳：OS 窗口/View、可选覆盖 FramePump、把 OS 面交给引擎。Kuikly / 原生 / CMP 等可多实现并存。
_Avoid_：把 UI 层写成引擎的一部分；把 KuiklyScene3d 当成唯一合法宿主；绕过 Engine 自建唯一泵模型却当官方契约

**Scene3dSurface**：
    Compose/Declarative 公开入口；Attr=`contentId` + `playing`；**0.3** 起事件含 `onReady` / `onError` / **`onPerf`**。
_Avoid_：业务手写 acquire/present；在 Compose 里每帧刷新 HUD（`onPerf` 约 1Hz）

**onPerf**：
    UI 层对引擎 `FramePerfSample` 的透传事件（约 1s）；挂回调时才让引擎 `perfListener` 记账。字段语义以引擎 ADR 0005 为准。
_Avoid_：本仓自算第二套 FPS；把 `frameMs` 当成 GPU 时间；未挂回调仍强制统计

**KRScene3dSurface**：
    原生 View 名（四端注册同一字符串）。
_Avoid_：KRWgpuSurface（已废弃命名）

**Scene3dContentRegistry**：
    common 侧 Scene/Camera → contentId，供原生 View 取回。
_Avoid_：把 Scene 序列化进 Attr JSON（H5 分堆另用 `bridgeSceneJson`）

**kmp-scene-3d**：
    跨平台引擎核（Scene 图 / PBR Renderer）；与具体 UI 框架无关。
_Avoid_：在本仓重实现 Mesh/PBR

**kmp-scene-3d-gltf / kmp-gltf**：
    引擎同仓可选包：加载真 glb 时由 Demo/业务 `implementation` 桥包；Core 可不强制捆绑 Draco。
_Avoid_：在 Kuikly Core 解析 glb；依赖 holm-gltf

**H5 冒烟**：
    仓内 `scripts/h5-smoke.mjs`（Playwright）：全量重建后对 home / models(SittingBox+Tokyo) / lights 做双 oracle（`__scene3dDiag`·draws/tris + 画布中心 luma）；产物 `build/h5-smoke/`。绿只证明工程门禁，**不**代替 `device-check-list` 真机勾选。
_Avoid_：把冒烟绿当成 0.4 H5 已勾；用会话里手工点浏览器当唯一验收

**EngineSurface / EngineSurfaces**：
    引擎公开建面契约；本 UI 层只调 `EngineSurfaces.create(平台 View, w, h)`，再经 `Engine` Present。
_Avoid_：本仓持有 `GpuSurface`；调用 `AndroidSurfaces`/`IosSurfaces`/… 

**图形后端 / kmp-wgpu**：
    引擎首发 GPU 后端，**后期可换**。本 UI 层 **不** 直接依赖 `kmp-wgpu` / `kmp-wgpu-surface`。
_Avoid_：FullscreenPass / ModelPass；本仓 `api`/`implementation` 裸依赖 wgpu
