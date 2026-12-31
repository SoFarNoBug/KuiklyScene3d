# KuiklyScene3d · AI 协作路由

## 项目概况

- 产品：**kuikly_scene_3d**（`kmp-scene-3d` 的 **Kuikly UI 层**，可发布）
- 模块：`:KuiklyScene3dCore` + `:scene3dDemo` + 四端 App
- Maven：`io.github.sofarnobug:kuikly-scene-3d`（**目标 0.5** 完整查看器 · [ADR 0003](docs/adr/0003-complete-viewer-ui-0.5.md)；**0.4** 同波引擎 ADR 0006 主实现已落地）
- 依赖（0.2+）：`kmp-scene-3d` + Kuikly；**禁止** Core 直接依赖 `kmp-wgpu*`；**0.5** 单包依赖合并后的 `kmp-scene-3d-gltf` 提供一等加载（不另拆 kuikly gltf 包）
- Demo：`home` / `models`（SittingBox·Tokyo）/ `lights` / `perf`；H5 `npm run h5-smoke`
- 门禁：[`docs/device-check-list.md`](docs/device-check-list.md) · Tokyo [`docs/reviews/device-check-list/tokyo-h5-parity.md`](docs/reviews/device-check-list/tokyo-h5-parity.md)

## 文档角色（按读者）

| 你是 | 打开 |
|---|---|
| 路人 / AI 检索：这是什么、支持哪些平台与能力 | [README.md](README.md)（项目门面） |
| 接入方 / 宿主编码 AI：全部公开 API 与用法 | [docs/guide.md](docs/guide.md)（接入指南） |
| 维护者 / 编码与构建 AI：架构、起服、编译门、H5 冒烟、发版 | **[CONTRIBUTING.md](CONTRIBUTING.md)** + 本文件（AI 硬规则） |
| 各端起服与排障细则 | [docs/specs/kuikly-dev-*/runbook.md](docs/specs/) |
| 术语 / 决策 / 门禁 / 进度 | [CONTEXT.md](CONTEXT.md) · [docs/adr/](docs/adr/) · [docs/device-check-list.md](docs/device-check-list.md) · [CHANGELOG.md](CHANGELOG.md) |

接手阅读顺序：本文件 → [CONTRIBUTING.md](CONTRIBUTING.md) → [CONTEXT.md](CONTEXT.md) → [ADR 0001](docs/adr/0001-kuikly-scene3d-as-ui-adapter.md) · [0002](docs/adr/0002-kuikly-ui-layer-zero-wgpu-0.2.md) · **[0003](docs/adr/0003-complete-viewer-ui-0.5.md)** · 引擎 [ADR 0007](../kmp-scene-3d/docs/adr/0007-complete-rendering-engine-0.5.md) → [docs/device-check-list.md](docs/device-check-list.md)。

## Runbook

| 端 | 路径 |
|---|---|
| 总入口 | [CONTRIBUTING.md](CONTRIBUTING.md) |
| Android | [docs/specs/kuikly-dev-android/runbook.md](docs/specs/kuikly-dev-android/runbook.md) |
| H5 | [docs/specs/kuikly-dev-h5/runbook.md](docs/specs/kuikly-dev-h5/runbook.md) |
| iOS | [docs/specs/kuikly-dev-ios/runbook.md](docs/specs/kuikly-dev-ios/runbook.md) |
| Ohos | [docs/specs/kuikly-dev-ohos/runbook.md](docs/specs/kuikly-dev-ohos/runbook.md) |
| 引擎核 | [../kmp-scene-3d/docs/runbook.md](../kmp-scene-3d/docs/runbook.md) |

## 硬规则

1. Core 是正式 artifact；`KRScene3dSurface` 实现不进 Demo 私货。
2. 引擎图只在 `kmp-scene-3d`；本仓只做 Kuikly 接入。
3. 公开 View 名固定 `KRScene3dSurface`。
4. **0.2**：零直接 wgpu；`EngineSurfaces` + 覆盖 FramePump；一 Surface 一 Engine。
5. **0.4**：Demo/业务按需引 `kmp-scene-3d-gltf`；Core 不解析 glb。
6. 改身份 / 分层先改 CONTEXT + ADR。
