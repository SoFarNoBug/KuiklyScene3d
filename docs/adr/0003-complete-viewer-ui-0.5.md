# 0.5：完整查看器 UI 层（手势 · 拾取 · 一等加载）

对齐引擎 [ADR 0007](../../kmp-scene-3d/docs/adr/0007-complete-rendering-engine-0.5.md)。审讯（2026-12-30）定：Kuikly UI 层在 0.5 与引擎同波验收「完整查看器」宿主能力；**不**另拆 `kuikly-scene-3d-gltf` 包。

## Status

Accepted · 2026-12-30  
版本目标：**0.5**（依赖引擎 0.5）。

## Decision

1. **单包** `kuikly-scene-3d`：Surface / 手势 / 拾取接线 / **一等 `loadGltf`（或同级命名）**；`implementation`（或文档约定的）依赖合并后的 **`kmp-scene-3d-gltf`**。空场景业务可不调加载 API，但坐标上接受该依赖（相对再拆第三/第四 glTF 包更清晰）。
2. **手势**：Surface 内置可开关查看器手势——单指轨道旋转、双指捏合缩放、双指平移；**默认开**；可关；与核内 Orbit/Turntable 打通；短触拾取与拖动手势有阈值。
3. **拾取**：透传引擎射线结果为 **`onPick`**（或同级事件）。
4. **加载**：四端同一套异步加载路径（进度/成功/失败）；H5 `bridgeSceneJson` / 临时 `modelAsset` **降为实现细节**，不再当业务主 API。
5. Core **仍禁止**直接依赖 `kmp-wgpu*`；仍禁止在 Demo 另起私有 View 名。

## Consequences

- Demo「完整用法」= `kuikly-scene-3d`（已带 glTF 加载）+ 引擎核传递依赖。
- 0.4 H5 分堆 workaround 在 0.5 门禁中改为走统一加载，旧 Attr 可过渡兼容一波后删除。

## Considered Options（摘要）

- 再拆 `kuikly-scene-3d-gltf` → 拒（gltf 包过多）。
- 手势只回调原始触点、加载仍业务自拼 → 拒（不完整查看器）。
