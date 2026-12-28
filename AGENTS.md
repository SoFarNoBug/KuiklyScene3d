# KuiklyScene3d · AI 协作路由

## 项目概况

- 产品：**kuikly_scene_3d**（Kuikly 3D 岛适配层，可发布）
- 模块：`:KuiklyScene3dCore` + `:scene3dDemo` + 四端 App
- Maven：`io.github.sofarnobug:kuikly-scene-3d`
- 依赖：`kmp-scene-3d`、`kmp-wgpu` / `kmp-wgpu-surface`（开发默认 includeBuild 旁路）

## 接手阅读顺序

1. 本文件
2. [CONTEXT.md](CONTEXT.md)
3. [docs/adr/0001-kuikly-scene3d-as-island-adapter.md](docs/adr/0001-kuikly-scene3d-as-island-adapter.md)
4. [docs/device-check-list.md](docs/device-check-list.md)

## 硬规则

1. Core 是正式 artifact；岛实现不进 Demo 私货。
2. 不依赖 Holm；不复制引擎图。
3. 公开 View 名固定 `KRScene3dSurface`。
4. 改身份 / 分层先改 CONTEXT + ADR。
