# runbook · kuikly-dev-ios

> 模拟器 / 真机起 Demo。维护者入口亦见根 [CONTRIBUTING.md](../../../CONTRIBUTING.md)。

## 前置

| 项 | 约定 |
|---|---|
| macOS + Xcode | 必填 |
| CocoaPods | `iosApp` 工程 |
| JDK | 打 KMP framework 时用 **17** |
| 旁路 | 同 Android：`../kmp-wgpu` + `../kmp-scene-3d` |
| Rust（改原生底座时） | `kmp-wgpu-native/build-ios.sh` → xcframework（Xcode **不**自动编） |

## 起服（Mac）

```bash
# 1) 改 kmp-wgpu-native 后（可选但改 Rust 必跑）
cd ../kmp-wgpu/kmp-wgpu-native   # 路径以本机 kmp-wgpu 仓为准
./build-ios.sh

# 2) KMP framework
cd /path/to/KuiklyScene3d
./gradlew :scene3dDemo:linkPodDebugFrameworkIosSimulatorArm64
# 真机：:scene3dDemo:linkPodDebugFrameworkIosArm64

# 3) Pods + Run
cd iosApp
pod install
open iosApp.xcworkspace
# 选 Simulator / 真机 → Run
# Xcode 另有「Copy Demo Models」：把 scene3dDemo/.../assets/models/*.glb 拷进 app bundle
```

入口：`home` → Models / Lights / IBL / Perf。

## 验收勾选

- [ ] 模拟器 Present：立方体 / SittingBox 可见
- [ ] `models`：Tokyo 加载后稳住（勿永久黑屏）
- [ ] `lights`：Dir / Spot / Point + Shadows ON/OFF 几何仍可见
- [ ] `perf`：S1 36 不因 remount 黑屏
- [ ] 旋转 / resize / 二次进页不崩
- [ ] 单指轨道 / 双指捏合平移（`gesturesEnabled` 默认开）
- [ ] 短触 `onPick`（拖动手势优先生效）
- [ ] 显式失败时 `Scene3dSurface` 大红字（非静默黑屏）
- [ ] 真机 arm64 同左

## 已知约定

- 公开 View 名固定 `KRScene3dSurface`（Swift 宿主登记同名）
- Core **零**直接 wgpu；Present 经 `EngineSurfaces`
- Demo `surfaceRemountKey` 在 iOS = `Unit`（禁止 mode/model `key` 拆层）
- Windows CI **无法**跑本端

## 相关路径

| 路径 | 说明 |
|---|---|
| `iosApp/iosApp/KuiklyExpand/Views/KRScene3dSurface.swift` | 原生 Present |
| `KuiklyScene3dCore/src/iosMain/` | bridge |
| [device-check-list.md](../../device-check-list.md) | 勾选 SoT |
