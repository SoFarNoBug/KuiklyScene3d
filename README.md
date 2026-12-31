# KuiklyScene3d（kuikly_scene_3d）

**[kmp-scene-3d](../kmp-scene-3d) 在 Kuikly 上的 UI 层**（可发布库）。

引擎负责 Scene / Camera / PBR 渲染；本仓负责把引擎接到 Kuikly 四端 View：Compose 入口 `Scene3dSurface`、原生名固定 `KRScene3dSurface`、建面走 `EngineSurfaces`、用平台 vsync 覆盖 `FramePump`。

|         |                                                          |
| ------- | -------------------------------------------------------- |
| Maven   | `io.github.sofarnobug:kuikly-scene-3d`（**目标 0.5** 完整查看器；0.4 实现 Unreleased） |
| 模块      | `:KuiklyScene3dCore` · `:scene3dDemo` · 四端 App           |
| 包名      | `com.jlj.kuiklyscene3d` / Demo `com.jlj.kuiklyscene3dui` |
| 端       | Android / iOS / 鸿蒙 / H5                                  |
| 引擎      | [kmp-scene-3d](../kmp-scene-3d) **目标 0.5**（ADR 0007）；0.4 主实现已落地 |
| Demo    | `home` · `models`（SittingBox / LittlestTokyo）· `lights` · `perf` |
| H5 门禁   | `npm run h5-smoke`（绿≠真机已勾） |

身份 SoT：[CONTEXT.md](CONTEXT.md) · [ADR 0001](docs/adr/0001-kuikly-scene3d-as-ui-adapter.md) · [ADR 0002](docs/adr/0002-kuikly-ui-layer-zero-wgpu-0.2.md) · **[ADR 0003](docs/adr/0003-complete-viewer-ui-0.5.md)** · 引擎 [ADR 0007](../kmp-scene-3d/docs/adr/0007-complete-rendering-engine-0.5.md) · [AGENTS.md](AGENTS.md)。

---

## 分层

```text
业务 / Demo（建 Scene、Camera、改 node.rotation …）
    │
    ▼
KuiklyScene3dCore     ← 本仓：Scene3dSurface / KRScene3dSurface / Registry
    │  EngineSurfaces + FramePump
    ▼
kmp-scene-3d          ← 引擎核
    │  implementation
    ▼
kmp-wgpu              ← GPU 底座（经引擎；UI 层 0.2 只依赖引擎 + Kuikly）
```

| 你要什么 | 用谁 |
|---|---|
| Kuikly 里挂引擎 Present | **本仓** `kuikly-scene-3d` |
| 只要引擎、自接原生 / CMP 等 | [kmp-scene-3d](../kmp-scene-3d) |
| 只要 GPU 算力 / 细 API | [kmp-wgpu](https://github.com/SoFarNoBug/kmp-wgpu) |

约定：**一个 `KRScene3dSurface` 对应一个 `Engine`**（随 View 创建/销毁）。

---

## 0.2 交付

| | 状态 | 依据 |
|---|---|---|
| Compose `Scene3dSurface` + 四端 `KRScene3dSurface` | **已有** | ADR 0002 |
| Core 依赖引擎 + Kuikly（Present 走 `EngineSurfaces`） | **已有** | ADR 0002 |
| 覆盖 FramePump；一 Surface 一 Engine | **已有** | ADR 0002 / AGENTS |
| Android / iOS / 鸿蒙 / H5 Present + Demo 旋转 | **已有** | [device-check-list](docs/device-check-list.md)（2026-12-29 勾完） |
| View 名固定 `KRScene3dSurface` | **已有** | ADR 0001 / AGENTS |

---

## 接入

```kotlin
dependencies {
    implementation("io.github.sofarnobug:kuikly-scene-3d:0.2.0")
    // 本地：implementation(project(":KuiklyScene3dCore"))
}
```

登记原生 View（四端同名）：

```kotlin
// Android
renderViewExport(KRScene3dSurfaceView.VIEW_NAME) { KRScene3dSurfaceView(it) }
// H5
renderViewExport(KRScene3dSurfaceView.VIEW_NAME) { KRScene3dSurfaceView() }
// iOS / Ohos：宿主注册同名 KRScene3dSurface（Swift / ArkTS）
```

Compose：

```kotlin
Scene3dSurface(
    scene = scene,
    camera = camera,
    modifier = Modifier.fillMaxSize(),
    playing = true,
    onReady = { },
    onError = { code, message -> },
)
```

Scene / 材质 / 灯用 **kmp-scene-3d** API；业务动画（如 yaw）放在业务 / Demo 侧。

---

## 能力矩阵

| | Android | iOS | 鸿蒙 | H5 |
|---|---|---|---|---|
| EngineSurfaces Present | ✅ | ✅ | ✅ | ✅ |
| 多立方体 depth + PBR 子集 | ✅ | ✅ | ✅ | ✅ |
| 平台 FramePump / playing | ✅ | ✅ | ✅ | ✅ |
| UI 零直接 wgpu（0.2） | ✅ | ✅ | ✅ | ✅ |

实际图形 API（Vulkan / Metal / GLES / WebGPU…）由引擎 → kmp-wgpu 决定，以运行时为准。

---

## 本地跑 Demo

旁路：`settings.gradle.kts` → `../kmp-wgpu` + `../kmp-scene-3d`；宿主 **AGP/Gradle 8.13**。

**Android**

```bash
./gradlew :androidApp:assembleDebug
```

**iOS**

```bash
./gradlew :scene3dDemo:linkPodDebugFrameworkIosSimulatorArm64
# Xcode 打开 iosApp/iosApp.xcworkspace
```

**鸿蒙**

```bash
./ohos_build.sh
sh ohosApp/runOhosApp.sh   # 需签名 + hdc 设备
```

**H5**（`8080` 宿主 + `8083` 业务包）

```bash
./gradlew :scene3dDemo:packLocalJSBundleDebug :h5App:jsBrowserDevelopmentWebpack
bash scripts/prepare-h5-serve.sh
node static_server/serve/index.js
# 另起静态服托管 h5App/build/kotlin-webpack/js/developmentExecutable
# http://127.0.0.1:8080/?page_name=home
```

**H5 冒烟**（工程门禁；≠ 真机勾选）

```bash
npm install          # 首次；依赖 Playwright（默认走本机 Chrome channel）
npm run h5-smoke     # 全量 rebuild + Playwright 双 oracle → build/h5-smoke/
```

勾选表：[docs/device-check-list.md](docs/device-check-list.md)。

完整起服 / 排障 / 全模式矩阵见 **[CONTRIBUTING.md](CONTRIBUTING.md)** 与：

| 端 | runbook |
|---|---|
| Android | [docs/specs/kuikly-dev-android/runbook.md](docs/specs/kuikly-dev-android/runbook.md) |
| H5 | [docs/specs/kuikly-dev-h5/runbook.md](docs/specs/kuikly-dev-h5/runbook.md) |
| iOS | [docs/specs/kuikly-dev-ios/runbook.md](docs/specs/kuikly-dev-ios/runbook.md) |
| Ohos | [docs/specs/kuikly-dev-ohos/runbook.md](docs/specs/kuikly-dev-ohos/runbook.md) |

---

## FAQ

**和 kmp-scene-3d？**  
本仓是它的 **Kuikly UI 层**；引擎还可有原生 / CMP 等其它 UI 层。

**View 名？**  
固定 `KRScene3dSurface`（四端同名登记）。

**wgpu 依赖落在哪？**  
0.2 起由引擎 `implementation` 拉 wgpu；本 Core 只依赖引擎 + Kuikly。换底座改引擎即可。

**鸿蒙曾黑屏？**  
`maxTextureDimension2D limit=0` 误拒 depth：修在 `kmp-wgpu-native` DeviceCaps；`ohos_build.sh` 拷新 `.so`。

---

## 仓库地图

| 路径 | 角色 |
|---|---|
| [`KuiklyScene3dCore/`](KuiklyScene3dCore/) | 可发布 UI 层 |
| [`scene3dDemo/`](scene3dDemo/) | 狗粮 `home` |
| [`androidApp/`](androidApp/) · [`iosApp/`](iosApp/) · [`ohosApp/`](ohosApp/) · [`h5App/`](h5App/) | 四端壳 |
| [`static_server/`](static_server/) | H5 `8083` |
| [`CONTEXT.md`](CONTEXT.md) · [`CONTRIBUTING.md`](CONTRIBUTING.md) · [`docs/adr/`](docs/adr/) · [`docs/device-check-list.md`](docs/device-check-list.md) · [`docs/specs/kuikly-dev-*/runbook.md`](docs/specs/) | 术语 / 起服 / 决策 / 勾选 |

引擎核 → **[kmp-scene-3d](../kmp-scene-3d)**
