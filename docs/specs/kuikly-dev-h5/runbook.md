# runbook · kuikly-dev-h5

> 浏览器冒烟 / 双端口起服 / 白屏与构建排障。维护者入口亦见根 [CONTRIBUTING.md](../../../CONTRIBUTING.md)。

## 结论

本仓 H5 可冒烟：**8080 宿主 + 8083 业务包**（精简 Node 静态服，**不用** Kuikly 官方 whistle）。  
工程门禁：`npm run h5-smoke`（绿 ≠ 真机表已勾）。

## 拓扑

```text
浏览器
  └─ http://127.0.0.1:8080/     ← h5App webpack 产物（index.html + h5App.js + assets）
         │  <script> 拉取
         └─ http://127.0.0.1:8083/nativevue2.js
                                    ← static_server/serve（scene3dDemo 业务包）
```

`index.html`：**先** `nativevue2.js`，**再** `h5App.js`。

## 前置

| 项 | 约定 |
|---|---|
| JDK | **17** |
| node | PATH 可用 |
| Playwright | `npm install`（h5-smoke；默认本机 Chrome channel） |

## 标准起服

```bash
# 业务包
./gradlew :scene3dDemo:packLocalJSBundleDebug

# 宿主 webpack + 静态资源补齐（webpack 会清空 developmentExecutable）
./gradlew :h5App:jsBrowserDevelopmentWebpack
bash scripts/prepare-h5-serve.sh

# 终端 A：8083 业务包
node static_server/serve/index.js

# 终端 B：静态托管 8080（或 webpack-dev-server，以本仓脚本为准）
# 打开：
# http://127.0.0.1:8080/?page_name=home
```

| page_name | 角色 |
|---|---|
| `home` | 入口 |
| `models` | SittingBox / LittlestTokyo（H5 经 `modelAsset` 宿主加载） |
| `lights` | Dir / Spot / Point + Shadows |
| `ibl` | studio ON/OFF |
| `perf` | S0 / S1 9 / S1 36 |

| 改了什么 | 重跑什么 |
|---|---|
| Demo / Core common 或 js | `packLocalJSBundleDebug` + **重启 8083** |
| `h5App` / webpack | `jsBrowserDevelopmentWebpack` + `prepare-h5-serve.sh` + 重启 8080 |
| `kmp-wgpu-native` wasm | 在 kmp-wgpu 仓 `build-wasm` 后同步进 `h5App/.../kmp-wgpu-native`，再 `prepare-h5-serve` + **硬刷新** |
| glb / Draco wasm | `prepare-h5-serve.sh`（拷 models + kmp-draco-native） |

## 工程门禁（h5-smoke）

```bash
npm install          # 首次
npm run h5-smoke     # rebuild + Playwright → build/h5-smoke/
```

动 H5 Present / models·lights / 静态资源 / glTF·Draco 路径后须先绿再回报。  
Tokyo 参考阈值见 [tokyo-h5-parity.md](../../reviews/device-check-list/tokyo-h5-parity.md)。

## 工程约定

1. **`h5App/webpack.config.d/output.js`（IIFE）**  
   禁止 UMD 整 key 覆盖 `window.com`（否则 `registerCallNative` 失败 → 白屏）。改 config.d 必须重启 webpack。
2. **`static_server/serve`**  
   零 npm 依赖；CORS `*`；找够大的 `nativevue2.js`。
3. **`prepare-h5-serve.sh`**  
   每次 webpack 后补 `kmp-wgpu-native` / `kmp-draco-native` / `assets/models/*.glb`。
4. **H5 分堆**  
   Scene/Camera 经 `bridgeSceneJson`；真模可走 `modelAsset`。Compose `surfaceRemountKey` 在 **js** 随状态变（须重建 View）；原生端禁止同模式 remount。

## 白屏 / 黑屏排障

| 现象 | 先查 | 处理 |
|---|---|---|
| `#root` 空 | Network 外链 Pending；`h5App.js` 是否 UMD | 去掉阻塞 CDN；确认 IIFE + 重启 webpack |
| 8080 通仍空 | 8083 `nativevue2.js` 体积是否数 MB | 重 pack；重启 serve |
| `ERR_CONNECTION_REFUSED` 8080 | 进程已死 | 独立终端 / `nohup`；浏览器打开确认，勿只 curl |
| 岛黑 + 大红字 | `onError` code/message | 按 code 修；CREATE/RENDER/MODEL_LOAD |
| Tokyo 加载失败 | fetch / Draco wasm / 路径 | Network 状态码；`prepare-h5-serve` 是否拷了 glb |
| 切负载黑屏 | H5 须 remount；原生勿跟抄 | js `surfaceRemountKey` 随 load；Android=Unit |

## 与 Android 对照

| | H5 | Android |
|---|---|---|
| 起服 | 本 runbook 双端口 | [kuikly-dev-android/runbook.md](../kuikly-dev-android/runbook.md) |
| 真模 | 宿主 `modelAsset` + fetch | Demo `IrGltfLoader` 同堆 |
| remount | 状态变可重建 View | **禁止** mode/model key 拆 Surface |
| gpuMs | 常 NaN | GLES NaN；Vulkan 可有数 |
