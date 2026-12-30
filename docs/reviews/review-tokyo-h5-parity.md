# Review · tokyo-h5-parity

- 依据：本轮 Tokyo「对齐 Holm 可加载」+ H5 smoke 验收（无独立 Plan 附件；对照对话与 h5-smoke 产物）
- 范围：
  - `kmp-scene-3d`：`IrGltfLoader` 烘焙 / outline 跳过、`PbrShaders`、`Renderer` 贴图上传、`Math.normalMatrix`
  - `KuiklyScene3d`：`Scene3dH5GltfImages`、`Scene3dModelsPager` 灯光、`scripts/h5-smoke.mjs`
  - `kmp-wgpu`：`WgpuJs.writeTexture` 批量视图
- 结论：**有条件通过**（开放 P0=0；代码侧 P1/P2 已关；仅余真机勾选）
- 验证快照：`npm run h5-smoke` ALL PASS · Tokyo luma≈52.7（`minLuma≥35`）· SittingBox≈10.2

## P0

无。

## P1

### P1-heuristic-overbroad · `isSilhouetteOverlay` 暗色无贴图误杀 — ✅ 已修

- 处置：仅按名 `outline` / `outline_*` / `*_outline` 跳过；去掉 RGB 阈值。`GltfLoadOptions.skipOutlineMaterials` 可关。

### P1-device-verify · Tokyo / SittingBox 四端观感 — 开放（表已出）

- 可执行档 → [`device-check-list/tokyo-h5-parity.md`](device-check-list/tokyo-h5-parity.md)
- 代码审不了：Android / iOS / Ohos 真机。

### P1-api-contract · 加载默认烘焙扁平化场景图 — ✅ 已修

- 处置：`GltfLoadOptions.bakeWorldTransforms`（默认 true；false 明确抛错）；ADR 0006 §4b + CONTEXT 术语已写。

## P2

### P2-double-sided-always · 片元始终翻法线 — ✅ 已修

- 处置：IR/`PhysicallyBasedMaterial.doubleSided` → UBO → 仅 `double_sided>0.5` 时翻法线。

### P2-smoke-luma-loose · Models 亮度闸偏松 — ✅ 已修

- 处置：`models-LittlestTokyo` 单独 `minLuma: 35`。

### P2-h5-decode-copy · 嵌入图进 Blob 逐字节 — ✅ 已修

- 处置：`byteArrayToUint8Array` 优先共享 `buffer` 视图。

## 真机

见可执行档（仍待勾）。

## 规范候选观察

1. glTF 加载：描边壳按**约定名**跳过（或 Options），勿用暗色无贴图启发式。 — 已落地
2. H5/wgpu：大贴图解码降采样 + 分块上传 + 禁止逐字节进 wasm。 — 已落地

## 修改记录

见 `kmp-scene-3d/CHANGELOG.md`、`KuiklyScene3d/CHANGELOG.md` Unreleased（码农 append）。
