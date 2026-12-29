# ADR 0001：KuiklyScene3d 作为 Kuikly UI 层（独立仓）

## Status

Accepted · 2026-12-28  
**0.2 职责/依赖见 [ADR 0002](0002-kuikly-ui-layer-zero-wgpu-0.2.md)**（取代下列第 2–3 条的旧表述）。本文件保留：独立仓、统一 View 名。

## Context

`kmp-scene-3d` 是薄引擎核。需要在 Kuikly 四端窗口上狗粮并作为可发布产品交付 Present 接入能力。

## Decision

1. 独立仓 `KuiklyScene3d`，Maven `io.github.sofarnobug:kuikly-scene-3d`。
2. ~~职责：Compose + 四端 View + 外泵 + 注入 `GpuSurface`。~~ → **0.2**：Kuikly UI 层；`EngineSurfaces` + 覆盖 FramePump；见 ADR 0002。
3. ~~`api` 依赖 `kmp-scene-3d` 与 `kmp-wgpu-surface`。~~ → **0.2**：只依赖引擎 + Kuikly；禁止直接 wgpu。
4. **禁止**在 Demo 另起私有 View 名；公开名固定 `KRScene3dSurface`。

## Consequences

- 引擎演进不绑 Kuikly；Kuikly 版本升级只动本仓 UI 层。
- 0.1：Present 经本仓触达 wgpu-surface。0.2：Present 经引擎公开面，本仓不直依赖 wgpu。
