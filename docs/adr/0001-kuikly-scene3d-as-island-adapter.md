# ADR 0001：KuiklyScene3d 作为岛适配层（非第二套引擎）

## Status

Accepted · 2026-12-28

## Context

`kmp-scene-3d` 是与 Kuikly / Holm **无关**的薄引擎核。需要在 Kuikly 四端窗口上狗粮并作为可发布产品交付岛能力。

## Decision

1. 独立仓 `KuiklyScene3d`，Maven `io.github.sofarnobug:kuikly-scene-3d`。
2. 职责仅限：Compose `Scene3dSurface` + 四端 `KRScene3dSurface` + 外泵 + 注入 `GpuSurface` 调 `Renderer.renderToSurface`。
3. `api` 依赖 `kmp-scene-3d` 与 `kmp-wgpu-surface`，业务可直接建 Scene/Mesh。
4. **禁止**依赖 Holm；**禁止**在 Demo 另起私有 View 名。

## Consequences

- 引擎演进不绑 Kuikly；Kuikly 版本升级只动本仓岛层。
- Present 资源能力由 `kmp-wgpu` tip 提供；本仓不绕开 Session 建离屏 blit。
