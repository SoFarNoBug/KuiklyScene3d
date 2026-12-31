# 开发者文档 · KuiklyScene3d

给**维护 / 共建本仓**的开发者。  
路人看根 [README.md](README.md)；身份看 [CONTEXT.md](CONTEXT.md) / [AGENTS.md](AGENTS.md)。

## 文档约定

| 读者 | 文件 |
|---|---|
| 路人 | 根 `README.md` |
| AI / 接手 | `AGENTS.md` → `CONTEXT.md` → ADR |
| 开发者起服 / 排障 | **本文件 + 下方 runbook** |
| 真机勾选 | [docs/device-check-list.md](docs/device-check-list.md) |

## 模块速览

```text
KuiklyScene3d/
├── KuiklyScene3dCore/   # 可发布 UI 层（Scene3dSurface / KRScene3dSurface）
├── scene3dDemo/         # Demo 页 home/models/lights/ibl/perf
├── androidApp / iosApp / h5App / ohosApp
├── static_server/       # H5 8083
├── scripts/             # prepare-h5-serve · h5-smoke
└── docs/specs/kuikly-dev-*/runbook.md
```

旁路：`../kmp-scene-3d` + `../kmp-wgpu`（+ `../kmp-draco`）。引擎狗粮细节见同伴仓 [kmp-scene-3d/docs/runbook.md](../kmp-scene-3d/docs/runbook.md)。

## Demo 起服（最短）

建议 **JDK 17**。

### Android

```bash
./gradlew :androidApp:installDebug
adb shell am start -n com.jlj.kuiklyscene3dui/.KuiklyRenderActivity
```

完整约定与**全模式矩阵**：**[docs/specs/kuikly-dev-android/runbook.md](docs/specs/kuikly-dev-android/runbook.md)**。

### H5

```bash
./gradlew :scene3dDemo:packLocalJSBundleDebug
./gradlew :h5App:jsBrowserDevelopmentWebpack
bash scripts/prepare-h5-serve.sh
node static_server/serve/index.js
# 另开 8080 托管 webpack 产物；打开 http://127.0.0.1:8080/?page_name=home
```

工程门禁：`npm install && npm run h5-smoke`。  
完整拓扑与白屏排障：**[docs/specs/kuikly-dev-h5/runbook.md](docs/specs/kuikly-dev-h5/runbook.md)**。

### 其它端

| 端 | 入口 |
|---|---|
| iOS | [docs/specs/kuikly-dev-ios/runbook.md](docs/specs/kuikly-dev-ios/runbook.md) |
| 鸿蒙 | [docs/specs/kuikly-dev-ohos/runbook.md](docs/specs/kuikly-dev-ohos/runbook.md) |

## 硬约定（摘录）

1. Core 正式 artifact；`KRScene3dSurface` 不进 Demo 私货。  
2. Core **零**直接 `kmp-wgpu*`；Present 经引擎 `EngineSurfaces`。  
3. 原生 Demo **禁止** `key(mode/model/load)` 拆 Surface（用 `surfaceRemountKey`）。  
4. 错误 SoT：`Scene3dSurface` 大红字（原生 `onError` + 同堆 `errorReport`）；Demo 加载失败用 `MODEL_LOAD_FAILED`，勿只写 HUD。  
5. 改身份 / 分层先改 CONTEXT + ADR。

## 审查与真机表

- [docs/device-check-list.md](docs/device-check-list.md)
- [docs/reviews/](docs/reviews/)
- Tokyo H5：[docs/reviews/device-check-list/tokyo-h5-parity.md](docs/reviews/device-check-list/tokyo-h5-parity.md)
