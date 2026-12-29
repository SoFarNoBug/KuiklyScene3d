# 0.2：Kuikly UI 层零 wgpu · 对齐引擎公开面

审讯（2026-12-29）定：本仓是 `kmp-scene-3d` 在 **Kuikly** 上的 UI 层实现（不是 UI 框架本体；引擎还可有原生 / CMP 等 UI 层）。对齐引擎 [ADR 0004](../../kmp-scene-3d/docs/adr/0004-engine-public-api-hides-wgpu-0.2.md)（相对路径以并列仓为准）。

## Status

Accepted · 2026-12-29  
**部分取代** [ADR 0001](0001-kuikly-scene3d-as-ui-adapter.md) 中职责描述与依赖条款（外泵 + 注入 `GpuSurface` + `api` wgpu-surface）。独立仓、View 名、禁 Demo 私有 View 名仍有效。

## Decision

1. **身份**：Kuikly DSL / Compose + 四端 `KRScene3dSurface`；业务经本层挂 Scene/Camera。
2. **依赖（0.2）**：Core **只** `api`/`implementation` 引擎与 Kuikly；**禁止**直接依赖 `kmp-wgpu` / `kmp-wgpu-surface`。
3. **Present**：`EngineSurfaces.create(平台 View, w, h)` → `EngineSurface`；**一个 Surface 一个 `Engine`**（随 View 创建/销毁）。
4. **帧泵**：用平台 vsync **覆盖**引擎默认 FramePump；不绕过 Engine 自建唯一官方泵。
5. **版本**：`0.1.x` 本地历史；**0.2** 与 scene 0.2 同波，四端重验。

## Consequences

- 业务不应再通过本仓传递依赖拿到 `GpuSurface`。
- 0.1 路径中直调 `*Surfaces.create` / 自管外泵在 0.2 实现波删除或内收。
