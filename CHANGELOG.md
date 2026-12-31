# Changelog

## Unreleased — 2026-12-31 · 跟随 kmp-wgpu 0.9 / kmp-scene-3d 迁移

- [CHANGE] 四端桥的 `EngineSurfaces.create(...)` 改为 `suspend` 调用（Android/iOS/鸿蒙用 `runBlocking` 包裹；H5 改为协程 `CoroutineScope` 建面，保留原回调节奏）
- [CHANGE] H5 `h5App/index.html` 的 `window.__kmpWgpu` 改为 0.9 契约：`idlCall` / `idlCallAsync` / `idlCanvasCreate` / `abiVersion` / `hasWgpu`（移除旧 `createSession`）；同步新版 `kmp_wgpu_native.js` + `_bg.wasm`（含 0.9 IDL wasm 运行时）
- [NOTE] Core 仍不直接依赖 `kmp-wgpu*`（ADR 0002 边界不变）；仅通过 `kmp-scene-3d` 间接使用
- [FIX] `ohosApp/entry/src/main/cpp/types/libscene3d_xc/index.d.ts`：重复声明的 `onPick` 参数导致 ArkTS 编译失败，已去重
- [TEST] 四端验证通过：Android 三星 SM-A505F / 鸿蒙 Mate 60 Pro 真机 / iOS iPhone Duo 模拟器（`SmokeRunner.runAll(ctx)` 10/10 + 首页 PBR 立方体渲染，含原生画布 present）；H5 `npm run h5-smoke` ALL PASS 4/4 页；`androidApp` jniLibs 与 `h5App` wasm 同步 0.9 最终产物（iOS 物理真机未跑）。结果登记见 `kmp-wgpu/docs/device-check-list-0.9.md`



## Unreleased / 0.5.0 — 2026-12-30

完整查看器 UI（ADR 0003；对齐引擎 ADR 0007）。

- [ADD] Core `api` 依赖 `kmp-scene-3d-gltf`；一等 `Scene3dGltf.loadInto` / `loadIntoAsync`
- [ADD] `gesturesEnabled`（默认开）+ Compose/Attr；Android / H5 接 `OrbitController`（轨道/捏合或滚轮）
- [ADD] iOS / Ohos 查看器手势：`Scene3dOrbitSession` + iOS UIGesture / Ohos `DispatchTouchEvent`（单指轨道、双指捏合+平移）
- [ADD] `onPick` 事件（短触 → `Engine.pick`）；Android / H5 / iOS / Ohos 四端接线；`onPerf` 透传 `gpuMs`
- [FIX] 大模（Tokyo）手势后看不到全貌：`OrbitController` 按初始 framing 抬 `maxDistance`（曾默认 80 夹死）；Ohos 双指 1↔2 过渡重基准、捏合中不 pan
- [NOTE] 引擎侧影/IBL/后处理 GPU 全栈与 tip 门禁仍随引擎 CHANGELOG BLOCKED 项

## Unreleased / 0.4.0 — 2026-12-29

对齐引擎 ADR 0006 Content-Complete；依赖 `kmp-scene-3d:0.4.0`。

- [CHANGE] Core / Demo 版本 **0.4.0**；`settings` 置换 `kmp-gltf` / `kmp-scene-3d-gltf` / `kmp-draco`
- [ADD] Demo 经 `IrGltfLoader` + `GltfMinimalGlb` 加载真 GLB；加 `PointLight`
- [ADD] H5 `Scene3dH5GltfImages`（JPEG 预解码≤2048）+ `npm run h5-smoke`（Tokyo `minLuma≥35`）
- [FIX] Review `tokyo-h5-parity`：Blob/ByteArray 批量视图；Models 展厅抬光
- [NOTE] 真机四端冒烟待勾（`docs/device-check-list.md`）；Tokyo 可执行档 `docs/reviews/device-check-list/tokyo-h5-parity.md`

## 0.3.0 — 2026-12-29

对齐引擎 ADR 0005 FramePerf；依赖 `kmp-scene-3d:0.3.0`。

- [ADD] `Scene3dSurface` / 四端 `onPerf` 透传 `FramePerfSample`（约 1Hz；挂回调才统计）
- [ADD] Demo 主页 HUD；`@Page("perf")` 压测页 S0 / S1_9 / S1_36
- [NOTE] iOS/Ohos 经 bridge `setPerfEnabled` + `takePerfSample` 轮询推送

## 0.2.0 — 2026-12-29

对齐引擎 ADR 0004 / 本仓 ADR 0002。

- [CHANGE] Core 去掉直接依赖 `kmp-wgpu` / `kmp-wgpu-surface`；只依赖 `kmp-scene-3d:0.2.0` + Kuikly
- [CHANGE] 四端 Present 改为 `EngineSurfaces` + `Engine` + 可覆盖 `FramePump`（Android Choreographer / H5 RAF / iOS·Ohos HostDriven + tick）
- [CHANGE] Demo 立方体 yaw 旋转移到 `scene3dDemo`（业务侧），Present View 不再改 `node.rotation`
- [FIX] Review `scene3d-0.2-api`：H5 分堆本地 yaw + bridge json 变更 re-put；Android 暂停停泵 / detach 先 destroy；`Engine.onRenderError` 接到 onError；Demo 去掉每帧 Compose state
- [FIX] Ohos 黑屏：Ark 重建勿拆 GPU session / unregister Compose `contentId`；OnFrame 诊断；`tick` 透传 render 错
- [FIX] Ohos 黑屏根因：`kmp-wgpu-native` DeviceCaps 在 HAL 回报 `maxTextureDimension2D=0` 时误拒 depth 贴图（抬底/跳过伪 0）
- [DOCS] 术语统一为 Kuikly UI 层 / Present；ADR 0001 文件改名 `…-as-ui-adapter`
- [NOTE] 0.1 本地历史；0.2 真机表见 `docs/device-check-list.md`（四端视觉已勾）
