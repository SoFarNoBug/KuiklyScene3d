# KuiklyScene3d · AI 协作路由

## 项目概况

- 产品：**kuikly_scene_3d**（`kmp-scene-3d` 的 **Kuikly UI 层**，可发布）
- 模块：`:KuiklyScene3dCore` + `:scene3dDemo` + 四端 App
- Maven：`io.github.sofarnobug:kuikly-scene-3d`（**0.3** 目标含 `onPerf`；**0.2** Present 已定；0.1 本地历史）
- 依赖（0.2+）：`kmp-scene-3d` + Kuikly；**禁止** Core 直接依赖 `kmp-wgpu*`（开发可用 includeBuild 旁路引擎）；**0.3** 对齐引擎 ADR 0005

## 接手阅读顺序

1. 本文件
2. [CONTEXT.md](CONTEXT.md)
3. [ADR 0001](docs/adr/0001-kuikly-scene3d-as-ui-adapter.md) · [0002](docs/adr/0002-kuikly-ui-layer-zero-wgpu-0.2.md)
4. [docs/device-check-list.md](docs/device-check-list.md)

## 硬规则

1. Core 是正式 artifact；`KRScene3dSurface` 实现不进 Demo 私货。
2. 引擎图只在 `kmp-scene-3d`；本仓只做 Kuikly 接入。
3. 公开 View 名固定 `KRScene3dSurface`。
4. **0.2**：零直接 wgpu；`EngineSurfaces` + 覆盖 FramePump；一 Surface 一 Engine。
5. 改身份 / 分层先改 CONTEXT + ADR。
