# runbook · kuikly-dev-android

> 真机装包 / 起 Demo / 排障。维护者入口亦见根 [CONTRIBUTING.md](../../../CONTRIBUTING.md)。

## 前置

| 项 | 本机约定 |
|---|---|
| JDK | **17**（勿用 25） |
| SDK | `local.properties` → `sdk.dir` |
| adb | `$ANDROID_HOME/platform-tools/adb` |
| 旁路 | `settings.gradle.kts` → `includeBuild("../kmp-wgpu")` + `../kmp-scene-3d`（+ `../kmp-draco`） |
| 真机 | USB 调试；`adb devices` 为 `device` |
| 宿主 | AGP / Gradle **8.13** |

## 装包（最短）

```bash
./gradlew :androidApp:installDebug
adb shell am start -n com.jlj.kuiklyscene3dui/.KuiklyRenderActivity
# 直达页（可选）
adb shell am start -n com.jlj.kuiklyscene3dui/.KuiklyRenderActivity -e pageName models
```

| 项 | 值 |
|---|---|
| applicationId | `com.jlj.kuiklyscene3dui` |
| Activity | `.KuiklyRenderActivity` |
| 入口页 | `home` |
| Demo 页 | `models` · `lights` · `ibl` · `perf` |

## 强制真编译再装（防假绿）

`installDebug` 若 **大量 UP-TO-DATE**、改过 Demo/Core 却像没进包：

```bash
./gradlew :scene3dDemo:clean :KuiklyScene3dCore:clean \
  :scene3dDemo:compileDebugKotlinAndroid :KuiklyScene3dCore:compileDebugKotlinAndroid \
  :androidApp:installDebug --rerun-tasks
```

漏测教训：只看默认态不够；装完须点完所有 chip（见下矩阵）。

## 真机全模式矩阵（必点）

| 页 | 必点项 | 期望 |
|---|---|---|
| home | 立方体旋转 | 可见；HUD fps/draws 有数 |
| models | SittingBox → **LittlestTokyo** | Tokyo 清场可暗闪一下，≥数秒后稳住可见；勿永久黑屏 |
| lights | **Dir / Spot / Point**；**Shadows ON/OFF** | 柱+地面始终可见；GLES 无实时影属预期 |
| ibl | studio ON/OFF | 明暗变化可辨 |
| perf | S0 → S1 9 → **S1 36** | draws/tris 上升；S1 36 不因 remount 黑屏 |

参考截图表：[a50-remount-matrix-2026-12-31.md](../../reviews/device-check-list/a50-remount-matrix-2026-12-31.md)。

## wgpu / GLES

- Present 经 `EngineSurfaces` → kmp-wgpu；A50 等常见 **`wgpu-m0-gl`** → 引擎 `glSafeMode`（无 HDR / 无实时影；片元走 GL-safe）。
- 改 `kmp-wgpu-native` 后须在 **kmp-wgpu** 仓编 Android so，再经引擎进本 Demo（Gradle **不**编 Rust）。
- 错误 SoT：`Scene3dSurface` 中央大红字（Present `CREATE/RENDER_*`、H5/`errorReport` 的 `MODEL_LOAD_FAILED` 等）。Demo 同堆加载失败须走 `errorReport`，勿只写 HUD 白字。

## 装包失败：用户拒权限

1. 手机上允许 USB 安装  
2. 再：

```bash
./gradlew :androidApp:assembleDebug
adb uninstall com.jlj.kuiklyscene3dui
adb install -r -g androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

## 构建产物锁文件

`classes.jar` 被占用：

1. `adb shell am force-stop com.jlj.kuiklyscene3dui`
2. `./gradlew --stop`
3. 关占用 IDE 索引后重装

## Demo 坑（原生）

| 现象 | 根因 | 处理 |
|---|---|---|
| 切 Spot/Point/Tokyo/S1 36 → 闪一下黑屏 | Compose `key(mode/model/load)` 拆 Surface | Demo 用 `surfaceRemountKey`：Android/iOS/Ohos=`Unit`，仅 H5 随状态变 |
| Tokyo 整模没了 | far 默认 100，大模被裁 | `frameCameraToScene` 抬 far；见 Demo `DemoSceneAabb.kt` |
| 大地片盖满竖屏 | 近裁剪 + GLES 深度 | 收地面尺寸 / 相机拉开；GL-safe 远→近排序 |
| HUD `gpuMs=NaN` | GLES 无 TIMESTAMP | 预期；Vulkan 才有有限正数 |

## 相关路径

| 路径 | 说明 |
|---|---|
| `androidApp/` | 壳；注册 `KRScene3dSurface` |
| `KuiklyScene3dCore/.../KRScene3dSurfaceView.kt` | Android Present + Choreographer 泵 |
| `scene3dDemo/` | `home` / `models` / `lights` / `ibl` / `perf` |
| [device-check-list.md](../../device-check-list.md) | 真机勾选 SoT |

## 与其它端

| 端 | runbook |
|---|---|
| H5 | [kuikly-dev-h5/runbook.md](../kuikly-dev-h5/runbook.md) |
| iOS | [kuikly-dev-ios/runbook.md](../kuikly-dev-ios/runbook.md) |
| Ohos | [kuikly-dev-ohos/runbook.md](../kuikly-dev-ohos/runbook.md) |
