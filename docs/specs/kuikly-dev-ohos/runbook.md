# runbook · kuikly-dev-ohos

> 鸿蒙编装 / 排障。维护者入口亦见根 [CONTRIBUTING.md](../../../CONTRIBUTING.md)。

## 前置

| 项 | 约定 |
|---|---|
| DevEco Studio | + OpenHarmony native SDK |
| rustup target | `aarch64-unknown-linux-ohos`（改 wgpu 原生时） |
| 签名 | DevEco 自动签名（首次必配） |
| 旁路 | `settings.ohos.gradle.kts` + KBA；coroutines `1.8.0-KBA-002` |

## App 编装

```bash
# 改 kmp-wgpu-native 后必先重编 so（Hvigor 不编 Rust；旧 so 会红字
# RENDER_FAILED create_bind_group_layout: unsupported sample_type 1）
cd ../kmp-wgpu/kmp-wgpu-native && ./build-ohos.sh
# 脚本默认写到 kmp-wgpu/ohosApp/...；再拷进本仓：
cp -f ../kmp-wgpu/kmp-wgpu-native/dist/ohos/libkmp_wgpu_native.so \
  ohosApp/entry/libs/arm64-v8a/

# 仓库根：KN libshared.so → ohosApp/entry/libs/arm64-v8a（也会尝试从 dist/ohos 拷 so）
./ohos_build.sh

# 装真机（需签名 + hdc）
sh ohosApp/runOhosApp.sh
```

首次签名：

1. DevEco 打开 `ohosApp/` → Project Structure → Signing Configs → Automatically generate signature  
2. 保存后 `build-profile.json5` 出现 `signingConfigs`（**勿提交远程密文**）  
3. 再跑 `runOhosApp.sh`

当前 `AppScope/app.json5` 的 `bundleName` 以仓库文件为准（历史可能仍为移植残留名；改名须同步签名与 hdc）。

## 验收

- [ ] Present：立方体 / 模型可见；`onReady` 有 backend
- [ ] `models` Tokyo / `lights` 全 chip / `perf` S1 36 不永久黑屏
- [ ] 显式失败大红字（含 Demo `MODEL_LOAD_FAILED` / `errorReport`）
- [ ] 旋转持续

真机勾选写 [device-check-list.md](../../device-check-list.md)。

## 坑

| 现象 | 根因 | 处理 |
|---|---|---|
| 自动签名假报 bundleName 非法 | `app.json5` UTF-8 **BOM** | `xxd` 查头三字节；去掉 BOM 后 Sync |
| 曾黑屏 · DeviceCaps tex2d=0 | wgpu DeviceCaps 误拒 depth | 修在 `kmp-wgpu-native`；`ohos_build` 拷新 so |
| NEEDED 写成宿主绝对路径 | IMPORTED so 无 SONAME | 编 so 带 `-Wl,-soname,...`；查 `llvm-readelf -d` |
| remount 黑屏 | Compose `key(mode…)` | Demo `surfaceRemountKey` Ohos=`Unit` |
| Tokyo `MODEL_LOAD_FAILED` / no JPEG | Ohos 默认解码器曾无 JPEG | `kmp-gltf` Image Kit CreateFromData（≤2048）；须重 `./ohos_build.sh` |
| 手指拖不动相机 | 曾 `DispatchTouchEvent=nullptr`（带 `libraryname` 时 ArkTS `onTouch` 不触发） | C-API 接 `OrbitController`（单指轨道/双指捏合平移）；须重 `./ohos_build.sh` |
| Tokyo 手势后看不到全貌 | `maxDistance=80` 夹死大模 framing；双指 1→2 跳飞 | `createController` 按初始距抬上限；捏合中不 pan |
| 短触无 `onPick` | 曾未接线 | `DispatchTouchEvent` UP + `scene3d_ohos_bridge_pick` → JS `onPick`；须重编 HAP |

## 相关路径

| 路径 | 说明 |
|---|---|
| `ohos_build.sh` | KN shared → libs |
| `ohosApp/entry/.../KRScene3dSurface.ets` | 壳登记 |
| `KuiklyScene3dCore/src/ohosArm64Main/` | bridge |
