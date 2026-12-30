# Device check · tokyo-h5-parity

关联审查：[`../review-tokyo-h5-parity.md`](../review-tokyo-h5-parity.md) · 复审 [`../review-tokyo-h5-parity-r2.md`](../review-tokyo-h5-parity-r2.md)

## 目标

确认 LittlestTokyo / SittingBox 在四端与 H5 smoke 一致：**彩模可见（非剪影）**；SittingBox 可辨轮廓（资产本暗可接受）。

## 前置

- 本地 `includeBuild` 含本波 `kmp-scene-3d`（含 `IrGltfLoader` outline 跳过）
- H5：`npm run h5-smoke` 已绿（参考，不替代真机）

## 用例

| # | 端 | 步骤 | 期望 | 结果 |
|---|-----|------|------|------|
| 1 | H5 | Models → LittlestTokyo，等 load | 熊猫招牌/店面/轨道可见；非全黑剪影；perf draws≈67 | ☐ |
| 2 | H5 | Models → SittingBox | 坐姿人+箱轮廓可见（可偏暗） | ☐ |
| 3 | Android | 同上 | 同 1–2 | ☐ |
| 4 | iOS | 同上 | 同 1–2 | ☐ |
| 5 | Ohos | 同上 | 同 1–2 | ☐ |

## 代码审不了 / 建议断言

- 大 JPEG atlas 真机解码是否掉帧/OOM
- 跳过 outline 后玻璃/线框是否缺件（P1-heuristic）
- Demo 抬光后是否过曝

## 签字

| 端 | 机型 / 浏览器 | 日期 | 人 |
|----|---------------|------|-----|
| H5 | | | |
| Android | | | |
| iOS | | | |
| Ohos | | | |
