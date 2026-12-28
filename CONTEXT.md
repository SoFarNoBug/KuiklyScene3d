# KuiklyScene3d

**Kuikly 岛适配层**（可发布库）：把 `kmp-scene-3d` 的 Scene/Camera/Renderer 接到四端 Kuikly View。
GPU 只经 `kmp-wgpu` / `kmp-wgpu-surface`；**不**复制引擎图；**不**依赖 Holm。

**产品名：** `kuikly_scene_3d`  
**Maven：** `io.github.sofarnobug:kuikly-scene-3d`（首波 `0.1.0`，对齐 scene 0.1 / wgpu 0.7）

## Language

**KuiklyScene3d / kuikly-scene-3d**：
    Kuikly Compose 岛 + 四端 `KRScene3dSurface` + 外泵；业务注入 Scene/Camera。
_Avoid_：第二套引擎；Holm；在 Demo 另起私有 View 名

**Scene3dSurface**：
    Compose/Declarative 公开入口；Attr=`contentId` + `playing`。
_Avoid_：业务手写 acquire/present

**KRScene3dSurface**：
    原生 View 名（四端注册同一字符串）。
_Avoid_：KRWgpuSurface（已废弃命名）

**Scene3dContentRegistry**：
    common 侧 Scene/Camera → contentId，供原生岛取回。
_Avoid_：把 Scene 序列化进 Attr JSON

**kmp-scene-3d**：
    薄引擎核（Scene 图 / PBR Renderer）；本仓 api 依赖透出。
_Avoid_：在本仓重实现 Mesh/PBR

**kmp-wgpu / GpuSurface**：
    Present Session + 细资源；宿主建 OS 表面后注入。
_Avoid_：FullscreenPass / ModelPass 作引擎主路径
