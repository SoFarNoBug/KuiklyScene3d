# KuiklyScene3d

Kuikly 四端 **3D 岛库**（`kuikly_scene_3d`）：宿主注入 Scene/Camera，库内建 `GpuSurface` 并外泵 `kmp-scene-3d` Renderer。

## Modules

| 模块 | 说明 |
|---|---|
| `:KuiklyScene3dCore` | 可发布库 · Maven `io.github.sofarnobug:kuikly-scene-3d` |
| `:scene3dDemo` | 狗粮页（多立方体 PBR） |
| `:androidApp` / `iosApp` / `ohosApp` / `h5App` | 四端壳 |

## Dev

旁路依赖（默认）：

```text
../kmp-wgpu   → kmp-wgpu / kmp-wgpu-surface
../kmp-scene-3d
```

Android：

```bash
./gradlew :androidApp:assembleDebug
```

注册岛（View 名固定 `KRScene3dSurface`）：

```kotlin
// Android
renderViewExport(KRScene3dSurfaceView.VIEW_NAME) { KRScene3dSurfaceView(it) }
// H5
renderViewExport(KRScene3dSurfaceView.VIEW_NAME) { KRScene3dSurfaceView() }
// iOS / Ohos：宿主注册同名 KRScene3dSurface（Swift / ArkTS）
```

公开 Compose 入口：

```kotlin
Scene3dSurface(scene = scene, camera = camera, playing = true)
```

Gradle / AGP 须 **8.13**（与 includeBuild 的 kmp-wgpu / kmp-scene-3d 对齐）。本地狗粮勿先打 Central；真机勾选见 device-check。

## Docs

- [CONTEXT.md](CONTEXT.md)
- [docs/adr/0001-kuikly-scene3d-as-island-adapter.md](docs/adr/0001-kuikly-scene3d-as-island-adapter.md)
- [docs/device-check-list.md](docs/device-check-list.md)
