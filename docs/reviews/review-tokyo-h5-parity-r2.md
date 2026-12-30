# Review · tokyo-h5-parity · r2

- 依据：上轮 [`review-tokyo-h5-parity.md`](review-tokyo-h5-parity.md) + 码农修复 diff（outline Options / doubleSided / H5 视图 / Tokyo minLuma）
- 范围：同基线（`kmp-gltf` / `kmp-scene-3d` / `kmp-scene-3d-gltf` / `KuiklyScene3d` Core+Demo+smoke）
- 结论：**有条件通过**（开放 P0=0；代码侧上轮 P1/P2 均已关；仅余 `P1-device-verify`）
- 验证快照：`npm run h5-smoke` ALL PASS · Tokyo luma≈52.7（`minLuma≥35`）· 截图彩模可见（draws≈68 / tris≈89k）

## 对照上轮

| 桶 / 项 | 状态 |
|---------|------|
| P1-heuristic-overbroad（按名跳过 outline；表外 ID，等同正确性） | 已关 |
| P1-api-contract（烘焙扁平契约；表外 ID，等同 `P1-doc-drift`） | 已关 |
| P1-device-verify | 未关 |
| P2-double-sided-always | 已关 |
| P2-smoke-luma-loose | 已关 |
| P2-h5-decode-copy | 已关 |
| 新开 | 无 |

## P0

无。

## P1

### P1-device-verify · Tokyo / SittingBox 四端观感 — 开放

- 可执行档 → [`device-check-list/tokyo-h5-parity.md`](device-check-list/tokyo-h5-parity.md)
- 代码审不了：Android / iOS / Ohos 真机解码与 Present；抬光后是否过曝；按名跳过 outline 后是否缺件
- H5 smoke 绿**不**替代四端勾选

## P2

无。

## 真机

见可执行档（仍待勾）。

## 规范候选观察

无。

## 待补桶

无。（上轮 `P1-heuristic-overbroad` / `P1-api-contract` 为表外 slug；本轮不重开，不补桶——行为已落 ADR 0006 §4b。）

## 修改记录

见 `kmp-scene-3d/CHANGELOG.md`、`KuiklyScene3d/CHANGELOG.md` Unreleased（码农 append；审核员不改）。
