# KuiklyScene3d 0.1 · 真机勾选

对齐 `kmp-wgpu` 0.7 Present 资源 + `kmp-scene-3d` `renderToSurface`。

| 端 | 清屏 Present | 多立方体 depth+PBR | 旋转外泵 | 备注 |
|---|---|---|---|---|
| Android | ☐ | ☐ | ☐ | Core `KRScene3dSurfaceView` 已接外泵；待真机 |
| iOS | ☐ | ☐ | ☐ | `KRScene3dSurface` Metal host 已注册；`IOS_BRIDGE_PENDING` 至 IosSurfaces 泵齐 |
| Ohos | ☐ | ☐ | ☐ | `KRScene3dSurface` XComponent 已注册；`OHOS_BRIDGE_PENDING` 至 OhosSurfaces 泵齐 |
| H5 | ☐ | ☐ | ☐ | Core `KRScene3dSurfaceView` JsSurfaces+RAF；待浏览器勾选 |

失败端标 **BLOCKED** + 原因，勿假装四端齐。

## 发版清单（真机勾完后再打渠道）

- Maven `io.github.sofarnobug:kuikly-scene-3d:0.1.0`
- 依赖：`kmp-wgpu`/`kmp-wgpu-surface` **0.7.x**、`kmp-scene-3d` **0.1.x**
- 消费方注册：`renderViewExport(KRScene3dSurface.VIEW_NAME, …)`
- 本地狗粮：`settings.gradle.kts` includeBuild `../kmp-wgpu` + `../kmp-scene-3d`；宿主 AGP/Gradle **8.13**
- 签名：仅 `-Psign=true` 时签
