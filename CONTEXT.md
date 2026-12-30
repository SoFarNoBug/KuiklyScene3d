# KuiklyScene3d

**kmp-scene-3d 在 Kuikly 平台上的 UI 层实现**（可发布库）：用 Kuikly DSL / Compose DSL 把引擎接到四端 View，并提供完整查看器宿主能力（手势 · 拾取 · 一等加载）。
引擎还可有其它 UI 层（各端原生、Compose Multiplatform 等）；本仓只负责 Kuikly 这一条。

**产品名：** `kuikly_scene_3d`  
**Maven：** `io.github.sofarnobug:kuikly-scene-3d`（**单包**；0.5 起依赖引擎合并后的 `kmp-scene-3d-gltf` 以提供加载 API）  
**版本：** `0.1`–`0.3` 历史；**`0.4`** 同波引擎 Content-Complete（引擎 [ADR 0006](../../kmp-scene-3d/docs/adr/0006-content-complete-0.4.md)）；**目标 tip `0.5`** 完整查看器（本仓 [ADR 0003](docs/adr/0003-complete-viewer-ui-0.5.md) · 引擎 [ADR 0007](../../kmp-scene-3d/docs/adr/0007-complete-rendering-engine-0.5.md)）。版本板：引擎 [roadmap](../../kmp-scene-3d/docs/roadmap.md)。

## Language

**KuiklyScene3d / kuikly-scene-3d**：
`kmp-scene-3d` 的 **Kuikly UI 层**：Compose `Scene3dSurface` + 四端 `KRScene3dSurface`；**一个 Surface 对应一个 Engine**；建面交给 `EngineSurfaces`；覆盖 FramePump；**0.5** 起含内置手势、`onPick`、一等 `loadGltf`。
_Avoid_：UI 框架本体；第二套引擎；Demo 私有 View 名；唯一合法宿主自称；再拆 `kuikly-scene-3d-gltf` 包

**UI 层（相对引擎）**：
引擎之上的宿主壳：OS 窗口/View、FramePump、手势接线、加载编排。
_Avoid_：把 UI 层写成引擎一部分；绕过 Engine 自建唯一泵模型当官方契约

**Scene3dSurface**：
Compose/Declarative 公开入口；Attr 含 `contentId` / `playing` 等；事件含 `onReady` / `onError` / `onPerf`；**0.5** 起 **`onPick`** 与可开关查看器手势。
_Avoid_：业务手写 acquire/present；每帧 Compose 刷 HUD；把 H5 `bridgeSceneJson` 当业务主 API

**loadGltf**（或同级命名）：
UI 层一等异步加载入口（uri/资产 → Scene）；四端同一套进度/成功/失败；内部走 `kmp-scene-3d-gltf`。
_Avoid_：H5 一套、原生一套；业务永久手写 `IrGltfLoader` 当唯一路径

**查看器手势**：
单指轨道旋转、双指捏合缩放、双指平移；默认开、可关；与核内 Orbit/Turntable 打通；与短触拾取有优先级。
_Avoid_：只有自动 Y 自旋冒充可交互查看器；强制业务自接原始触点

**onPick**：
UI 层对引擎射线拾取结果的事件透传。
_Avoid_：无拾取却声称完整查看器

**onPerf**：
透传引擎 `FramePerfSample`（约 1s）；挂回调才记账。**0.5** 字段含引擎侧 `gpuMs` 等时原样透传。
_Avoid_：本仓自算第二套 FPS；把 `frameMs` 当 GPU 时间

**KRScene3dSurface**：
原生 View 名（四端同一字符串）。
_Avoid_：KRWgpuSurface

**Scene3dContentRegistry**：
common 侧 Scene/Camera → contentId。
_Avoid_：把 Scene 序列化进 Attr 当同堆主路径

**kmp-scene-3d**：
跨平台完整渲染引擎核。
_Avoid_：在本仓重实现 Mesh/PBR/阴影/IBL

**kmp-scene-3d-gltf**：
引擎唯一 glTF 包；本仓 0.5 加载 API 依赖它。
_Avoid_：在 Core 内再实现一份解析；holm-gltf；单独的 `kmp-gltf` 业务坐标（过渡除外）

**H5 冒烟**：
`scripts/h5-smoke.mjs`；绿只证明工程门禁，**不**代替真机表。
_Avoid_：冒烟绿当成四端已勾

**EngineSurface / EngineSurfaces**：
只经引擎建面与 Present。
_Avoid_：本仓持有 `GpuSurface`；直调各端 `*Surfaces`

**图形后端 / kmp-wgpu**：
本 UI 层 **不** 直接依赖 `kmp-wgpu*`。
_Avoid_：FullscreenPass / ModelPass；裸依赖 wgpu
