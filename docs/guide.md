# KuiklyScene3d 接入指南（0.9 / 0.5 目标）

写给**要把 3D 画布接进 Kuikly 页面的人（以及宿主项目的编码 AI）**：本库有什么 API、每个 API 怎么用、四端怎么挂原生 View、密集坑在哪里。
本库是 [kmp-scene-3d](../../kmp-scene-3d) 的 **Kuikly UI 层**；Scene / Material / Light / Camera 等引擎 API 见 [kmp-scene-3d 接入指南](../../kmp-scene-3d/docs/guide.md)。
代码省略 import；公开类型都在 `com.jlj.kuiklyscene3d`。

## 1. 依赖

```kotlin
implementation("io.github.sofarnobug:kuikly-scene-3d:<version>")
// 本地狗粮直接用工程模块：
// implementation(project(":KuiklyScene3dCore"))
```

- 版本看仓内 `gradle.properties` 的 `MAVEN_VERSION`（当前分支开发中，未发新渠道版本；本地走 `includeBuild("../kmp-scene-3d")` + `../kmp-wgpu`，见 [CONTRIBUTING.md](../CONTRIBUTING.md)）。
- Core 以 `api` 暴露引擎 `kmp-scene-3d` 与 `kmp-scene-3d-gltf` 类型（`Scene` / `PerspectiveCamera` / `GltfLoadOptions` 等直接可用）；**不**直接依赖 `kmp-wgpu*`（GPU 由引擎 `implementation` 带入）。
- 各端原生 GPU 库由引擎依赖携带（Android `libkmp_wgpu_native.so`、iOS `KmpWgpuNative.xcframework`、鸿蒙 `libkmp_wgpu_native.so`、H5 `kmp_wgpu_native.js` + `.wasm`）。

## 2. API 全景

| 对象 | 作用 |
|---|---|
| `Scene3dSurface(scene, camera, …)`（`@Composable`） | **推荐入口**：登记 Scene/Camera 并驱动原生 `KRScene3dSurface`，自带错误大红字、事件回调 |
| `Scene3dSurfaceView` / `Scene3dSurfaceAttr` / `Scene3dSurfaceEvent` | 声明式节点（Kuikly View DSL），与原生 View 一一对应 |
| `ViewContainer<*, *>.Scene3dSurface { … }` | 声明式 DSL 扩展（在 `ViewContainer` 里挂节点） |
| `Scene3dGltf` | 一等 glTF 加载：`loadInto` / `loadIntoAsync`（底层 `IrGltfLoader`） |
| `Scene3dContentRegistry` | common 侧 `Scene`/`PerspectiveCamera` ↔ `contentId` 注册表（单线程 UI/渲染宿主） |
| `Scene3dBridgeCodec` | H5 跨堆 Scene/Camera JSON 编解码（内部/宿主用） |
| `SceneSpinYAnimator` | 四端共用的 Y 自转动画（T·Ry·RS，按节点自身位置转） |
| `Scene3dOrbitSession` | iOS/Ohos 查看器轨道会话（每 `contentId` 一个 `OrbitController`） |
| `Scene3dPickHit` | 拾取载荷数据类（`nodeName` / `distance` / `x` / `y` / `z`） |
| `KRScene3dSurfaceView`（Android/H5 类） | 原生 View 实现（Android `SurfaceView` / H5 `HTMLCanvasElement`） |
| `Scene3dWgpuIosBridge` / `Scene3dWgpuOhosBridge` | iOS / Ohos 原生壳桥（Swift / C++ 壳调用；业务不直接调） |
| `Scene3dH5GltfImages`（js） | H5 宿主 glb 嵌入图（含 JPEG）预解码，配合 `IrGltfLoader` 使用 |

## 3. 四端接入步骤

### 3.1 注册原生 View（四端同名 `KRScene3dSurface`）

原生 View 名固定字符串 **`KRScene3dSurface`**（`Scene3dSurfaceView.VIEW_NAME`）。

**Android**（`androidApp/.../KuiklyRenderActivity.kt`）：

```kotlin
import com.jlj.kuiklyscene3d.KRScene3dSurfaceView
renderViewExport(KRScene3dSurfaceView.VIEW_NAME) { KRScene3dSurfaceView(it) }
```

**H5**（`h5App/src/jsMain/kotlin/KuiklyWebRenderViewDelegator.kt`）：

```kotlin
import com.jlj.kuiklyscene3d.KRScene3dSurfaceView
kuiklyRenderExport.renderViewExport(KRScene3dSurfaceView.VIEW_NAME) { KRScene3dSurfaceView() }
```

页面还需：① 加载 `kmp-wgpu-native/kmp_wgpu_native.js` 与 `_bg.wasm` 并暴露 `window.__kmpWgpu`（0.9 契约，见 §9）；② 先加载业务包 `nativevue2.js`（8083）再加载 `h5App.js`；③ `prepare-h5-serve.sh` 补齐 `kmp-wgpu-native` / `kmp-draco-native` / 模型资源。

**iOS**：宿主 App 引入 Swift 的 `KRScene3dSurface`（`@objc(KRScene3dSurface)`，参考实现 `iosApp/iosApp/KuiklyExpand/Views/KRScene3dSurface.swift`）。它内部用 `MetalHostView`（`CAMetalLayer`）+ `CADisplayLink` + `Scene3dWgpuIosBridge` 挂引擎；Kuikly 按 ObjC 类名自动定位这个 View，无需手写注册表。宿主 target 需链接 KMP framework（含 `kuikly-scene-3d` + 引擎 + `KmpWgpuNative.xcframework`）。

**HarmonyOS**：ArkTS 壳实现同名 `KRScene3dSurface`（`ohosApp/entry/src/main/ets/kuikly/components/KRScene3dSurface.ets`，XComponent + `libscene3d_xc.so`），并在 View 工厂注册：

```ts
// ohosApp/entry/src/main/ets/kuikly/KuiklyViewDelegate.ets
map.set(KRScene3dSurface.VIEW_NAME, () => new KRScene3dSurface());
```

同时按 [Ohos runbook](specs/kuikly-dev-ohos/runbook.md) 把 `libshared.so`、`libkmp_wgpu_native.so`、`libkmp_draco_native.so` 放进 `entry/libs/arm64-v8a/`。

> 本仓四端 App 是参考宿主；把 `KRScene3dSurface` 适配到自己的壳时（Android/H5 Kotlin 类可直接复用，iOS/Ohos 复制参考实现并按工程改包名/资源路径）。

### 3.2 Compose 用法（推荐）

```kotlin
@Composable
fun ScenePage() {
    val engineScene = remember { Scene(ambient = 0.1f, environment = Environment.studio()) }
    val camera = remember { PerspectiveCamera(position = Vec3(2.2f, 1.6f, 2.8f), target = Vec3.ZERO) }
    // 场景内容用 kmp-scene-3d API 填（scene.addNode / addLight …）
    Scene3dSurface(
        scene = engineScene,
        camera = camera,
        modifier = Modifier.fillMaxSize(),
        playing = true,
        gesturesEnabled = true,
        onReady = { /* 首帧就绪 */ },
        onError = { code, message -> /* CREATE_FAILED / RENDER_FAILED / MODEL_LOAD_FAILED / BRIDGE_DECODE_FAILED */ },
        onPerf = { s -> /* s.fps / s.frameMs / s.drawCalls / s.triangleApprox / s.gpuMs */ },
        onPick = { nodeName, distance, x, y, z -> /* 短触命中 */ },
    )
}
```

`Scene3dSurface` 参数表（`Scene3dSurface.kt`）：

| 参数 | 默认 | 说明 |
|---|---|---|
| `scene` / `camera` | 必填 | `Scene` / `PerspectiveCamera`；内部 `Scene3dContentRegistry.register` 生成 `contentId`（同一对实例复用同 id） |
| `modifier` | `Modifier` | 外层 Box 修饰（填满等） |
| `playing` | `true` | 是否播放（暂停时帧泵停，不销毁会话） |
| `spinPhasePerIndex` | `1.2f` | H5 分堆/自转：每节点相位偏移（`SceneSpinYAnimator.DEFAULT_PHASE`） |
| `spinSpeed` | `0.6f` | 自转角速度 rad/s（`DEFAULT_SPEED`） |
| `modelAssetPath` | `null` | **仅 H5**：相对 assets 的 glb 路径（如 `models/SittingBox.glb`）；非空时宿主 fetch + 加载真模，忽略 bridge 节点列表（灯/相机/ambient 仍取 bridge） |
| `gesturesEnabled` | `true` | 查看器手势开关（单指轨道 / 双指捏合 / 双指平移） |
| `errorReport: Pair<String, String>?` | `null` | **同堆**业务错误注入（`code to message`），与原生错误共用大红字；`null` 不主动清屏（避免盖住原生 onError） |
| `onReady` | `null` | 原生 `onReady` 回调（同时清掉错误 banner） |
| `onError(code, message)` | `null` | 原生 `onError` 透传（banner 同时显示） |
| `onPerf(FramePerfSample)` | `null` | 引擎帧采样（约 1s 一窗；`gpuMs` 无 Query 时 `NaN`） |
| `onPick(nodeName, distance, x, y, z)` | `null` | 短触射线拾取（拖动手势优先，不算点击） |

语义要点：

- **改动场景不必重组**：直接改 `node.position` / 材质字段 / 相机字段即可，原生每帧读同一对象（同堆 Android / iOS / Ohos）。
- **H5 跨堆**：Scene/Camera 经 `bridgeSceneJson` 快照（网格近似 cuboid AABB、支持点光/方向光/localTransform/子节点）；Compose 重组时推送新快照。H5 真模走 `modelAssetPath`（`IrGltfLoader` 全量真实网格）。
- **错误状态**：`onError` 触发时组件自动在画布中央叠红字（`code\nmessage`）；下一次 `onReady` 或 `contentId`/`modelAssetPath` 变化时清除；业务用 `errorReport` 注入同款红字。
- **一句约定**：一个 `KRScene3dSurface` 对应一个 `Engine`（随 View 创建/销毁），不要在多个页面复用同一个 View 实例。

### 3.3 声明式节点 DSL

```kotlin
val contentId = Scene3dContentRegistry.register(scene, camera)
Scene3dSurface {  // ViewContainer<*, *>.Scene3dSurface 扩展
    attr {
        contentId(contentId)
        playing(true)
        gesturesEnabled(true)
        // H5 专用：modelAsset("models/SittingBox.glb") / bridgeSceneJson(json)
        //          spinPhasePerIndex(0.15f) / spinSpeed(1.2f)
    }
    event {
        onReady { json -> /* JSONObject：Android/H5 为空对象，Ohos 含 backend */ }
        onError { json -> /* code / message */ }
        onPerf { json -> /* fps / frameMs / drawCalls / triangleApprox / gpuMs */ }
        onPick { json -> /* nodeName / distance / x / y / z */ }
    }
}
```

- `attr` 方法：`contentId(id)`、`playing(v)`、`gesturesEnabled(v)`、`bridgeSceneJson(json)`、`spinPhasePerIndex(v)`、`spinSpeed(v)`、`modelAsset(path)`。
- `event` 回调载荷为 `JSONObject`（字段名同上表；与 Compose 回调一一对应）。
- 需要`Scene`/相机对象时用 Compose 入口更省事；声明式入口适合纯 Kuikly DSL 工程（`contentId` 由 `Scene3dContentRegistry.register(scene, camera)` 生成）。
- 内容注册表：`Scene3dContentRegistry.register(scene, camera): String`、`get(id)`、`put(id, scene, camera)`、`unregister(id)`。同堆主路径用 `register`；页面销毁时可 `unregister(contentId)` 释放引用。

## 4. glTF 加载

```kotlin
suspend fun loadModel(scene: Scene, bytes: ByteArray) {
    try {
        Scene3dGltf.loadIntoAsync(scene, bytes, GltfLoadOptions(bakeWorldTransforms = false, skipOutlineMaterials = true))
    } catch (e: GltfLoadException) {
        // 解析/资源/Draco/KTX2 失败
    }
}
```

- `Scene3dGltf.loadInto(scene, bytes, options)`：同步追加进 `scene`；`loadIntoAsync`：切 `Dispatchers.Default` 后台执行（仍为 `suspend`）。
- `GltfLoadOptions(bakeWorldTransforms = false, skipOutlineMaterials = true)`：默认**保留节点层次**（可运行时改变子节点）；`bakeWorldTransforms = true` 才烘焙扁平。
- 支持 Draco 压缩网格、缺切线自动生成、KTX2（未压缩 RGBA8 全端；Basis 超压缩仅 Android 原生加速，其它端抛 `GltfLoadException`）。
- H5 宿主加载嵌入图（尤其 JPEG）：`Scene3dH5GltfImages.withPreloadedDecoders(glb)` 然后再 `loadInto`（`modelAssetPath` 路径内部已自动处理；失败报 `MODEL_LOAD_FAILED`）。
- 模型加载失败 UI 约定：Demo 把错误放进 `errorReport = "MODEL_LOAD_FAILED" to msg`（同堆显示大红字）。

## 5. 手势、拾取与性能事件

- **手势**（默认开，`gesturesEnabled = false` 关）：单指拖拽轨道旋转；双指捏合缩放（H5 鼠标滚轮）；双指平移；短触（位移未超阈值）作为 click → `Engine.pick` → `onPick`。iOS/Ohos 经 `Scene3dOrbitSession` 维护每 `contentId` 的 `OrbitController`（初始 `maxDistance = max(初始距离*4, 80)`，大模型不会被夹进模型里）；Android/H5 用同一 `Scene3dOrbitSession.createController(camera)` / `OrbitController` 语义。
- **`onPick`**：载荷 `nodeName`（节点 `name`；空名节点可能拿不到有意义名字）、`distance`、世界坐标 `x,y,z`；底层 `Engine.pick` 是 AABB 近似，不依赖物理引擎。
- **`onPerf`**：透传引擎 `FramePerfSample`（`fps`、`frameMs` CPU 提交墙钟均值、`drawCalls`、`triangleApprox`、`gpuMs`；`gpuMs` 在无 TIMESTAMP_QUERY / GLES / H5 下诚实为 `NaN`）。只有声明回调才启用原生性能统计与 `onPerf` 推送；HUD/UI 不要每帧刷新，用约 1s 的采样节流。
- **`onReady`**：建面与会话创建完成、首帧可渲染时触发（Compose 回调无参数；声明式 JSON：Android/H5 为空对象，鸿蒙壳含 `backend`）。

## 6. 错误码与调试

| 错误码 | 触发 | 处理 |
|---|---|---|
| `CREATE_FAILED` | 引擎建面失败（原生运行时缺失 / 参数空 / 无适配器 / 渲染能力初始化失败） | 看 `onError` message 与原生日志；确认 `kmp-wgpu` 原生产物版本；H5 看 `window.__kmpWgpu.error` |
| `RENDER_FAILED` | 帧提交异常（管线/资源/尺寸/后端） | 看 message（含 GpuException 提示）；`pushErrorScope` 思路见 kmp-wgpu guide；GL 安全模式勿按 HDR 调参 |
| `MODEL_LOAD_FAILED` | glTF fetch / 解析 / Draco / KTX2 失败 | 检查资源路径、Draco wasm、KTX2 平台支持 |
| `BRIDGE_DECODE_FAILED` | H5 bridge JSON 解码失败 | 检查 `bridgeSceneJson` 是否过期/格式错；别手写非法 JSON |
| `BLOCKED` | 原生桥未解析（缺 so / 库加载失败） | 检查各端原生库是否在包内、`libshared.so` / `libscene3d_xc.so` 是否随 HAP/AAR/framework 发布 |

调试渠道：Android logcat tag `KRScene3dSurface` / `Scene3dXc`；iOS NSLog `[KRScene3dSurface]`；H5 `window.__scene3dDiag`（含 session-ready / model-load-ok / error 阶段）；鸿蒙 hilog tag `Scene3dXc`。显式失败默认会以大红字显示在画布中央，不要只写 HUD。

## 7. iOS / 鸿蒙原生壳桥（给壳层适配用）

- iOS Swift 壳（参考 `iosApp/.../KRScene3dSurface.swift`）通过 `Scene3dWgpuIosBridge.shared` 驱动：
  `create(metalLayerPtr: Int64, width: Int32, height: Int32) -> Int64`（0 失败，`lastCreateError()` 看原因；内部 `runBlocking` 调 suspend 建面）、`resize(handle, width, height)`、`tick(handle, contentId, dtSecs) -> Bool`（CADisplayLink 每帧）、`setPerfEnabled(handle, enabled)`、`takePerfSample(handle)`、`backendId(handle)`、`destroy(handle)`、`orbitByPixels/zoomByFactor/panByPixels`、`pick(handle, contentId, viewportX, viewportY)`、`unregisterContent(contentId)`。
- 鸿蒙 ArkTS 壳（`KRScene3dSurface.ets`）走 XComponent + `libscene3d_xc.so`（C++ `scene3d_xc_plugin.cpp`）dlsym `libshared.so` 里的 `@CName` 桥（`scene3d_ohos_bridge_create/tick/resize/destroy/...`），XComponent 的 `OHNativeWindow*` 在 C++ 回调里拿到；`onPick` 经 `pick` 回传。
- 这两个桥都是**壳层接口**：业务页面只用 `Scene3dSurface` Compose/声明式 API；如自建 iOS/Ohos 壳可复刻参考实现并保持相同生命周期（Surface 创建→建 Engine；尺寸变→resize；每帧→tick；销毁→destroy）。

## 8. H5 宿主契约

1. `index.html` 加载顺序：`kmp-wgpu-native/kmp_wgpu_native.js` → 初始化 `window.__kmpWgpu`（0.9 契约：`ready/abiVersion/hasWgpu/idlCall/idlCallAsync/idlCanvasCreate`，完整 contract 见 [kmp-wgpu guide](../../kmp-wgpu/docs/guide.md) §11）→ `nativevue2.js`（8083）→ `h5App.js`。
2. `h5App/src/jsMain/resources/kmp-wgpu-native/` 必须与 `kmp-wgpu/kmp-wgpu-native/npm/` 同步（改 Rust 后在 kmp-wgpu 仓 `build-wasm.sh` 重编并同步，勿只改一边）。
3. H5 宿主提供静态资源：`assets/models/*.glb`（`modelAssetPath` 用相对路径 fetch）、Draco wasm（`kmp-draco-native`）；`prepare-h5-serve.sh` 会补齐到 webpack 产物目录。
4. 跨堆内容：原生已注册的 Scene 对象不会传进 H5 堆；`Scene3dSurface` 每次重组编码 `bridgeSceneJson`（相机/ambient/灯/节点 AABB）送给 H5 堆；要真实模型请设 `modelAssetPath`。H5 侧自转由 `spinPhasePerIndex` / `spinSpeed` 驱动。
5. 509x 坑：webpack `h5App/webpack.config.d/output.js` 必须 IIFE（禁止 UMD 覆盖 `window.com`），改后重启 webpack；8083 业务包体应数 MB，否则 8080 白屏。

## 9. 平台说明与排错

- **Android**：SurfaceView + Choreographer 帧泵；手势/拾取在原生渲染线程消费，`onPick` 走短触阈值判定；GLES 路径（旧设备/鸿蒙）跳过 HDR 与实时阴影，`gpuMs` 为 `NaN`。
- **iOS**：`CAMetalLayer` + `CADisplayLink`；`MetalHostView` 需设置 `drawableSize` 与像素尺寸一致（Swift 壳已处理）；模拟器 arm64 已通，物理真机待设备验证。
- **HarmonyOS**：XComponent 的 `OHNativeWindow*` 交给 `OhosSurfaces.createCanvasContext`；`libshared.so` / `kmp_wgpu_native.so` / `kmp_draco_native.so` 必须同目录（`entry/libs/arm64-v8a/`）；曾因缺新 `libkmp_wgpu_native.so` 黑屏。
- **H5**：见 §8；wasm 未更新会出现黑屏/`原生运行时不可用` → 重编 wasm 并硬刷新；`window.__scene3dDiag` 可查 `session-ready` / `pump-tick` / `model-load-ok` / 错误阶段。
- 通用：`EngineSurfaces.lastCreateError()`、`window.__kmpWgpu.error`、H5 `h5-smoke` 门禁产物 `build/h5-smoke/`；0.5 端态门禁见 [docs/device-check-list.md](device-check-list.md)。

## 10. 相关文档

| 文档 | 用途 |
|---|---|
| [kmp-scene-3d 接入指南](../../kmp-scene-3d/docs/guide.md) | Scene / Material / Light / Camera / Animation / PostProcess / Pick 等引擎 API |
| [kmp-wgpu 接入指南](../../kmp-wgpu/docs/guide.md) | GPU 原语 API 与 H5 `window.__kmpWgpu` 契约 |
| [CONTRIBUTING.md](../CONTRIBUTING.md) | 维护者开发者文档（起服、编译门、H5 冒烟、发版） |
| [docs/specs/kuikly-dev-*/runbook.md](specs/) | 四端起服与排障细则 |
| [CONTEXT.md](../CONTEXT.md) · [ADR 0003](adr/0003-complete-viewer-ui-0.5.md) | 术语与设计决定 |
| [docs/device-check-list.md](device-check-list.md) | 四端真机门禁 |
