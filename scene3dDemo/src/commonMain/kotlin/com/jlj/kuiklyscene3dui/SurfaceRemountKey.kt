package com.jlj.kuiklyscene3dui

/**
 * Demo `key(...)` 路由：H5 分堆须随状态重建 View；Android/iOS/Ohos 同 Scene 引用保持 Surface。
 * 原生上 `key(mode/model/load)` 会拆 EGL/wgpu Present → 闪一下后黑屏（S1 36 / Tokyo / Lights Spot…）。
 */
internal expect fun surfaceRemountKey(vararg parts: Any?): Any
