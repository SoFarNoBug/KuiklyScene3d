package com.jlj.kuiklyscene3d

/**
 * UI 层 [onPick] 载荷（对齐 Compose 事件字段）。
 */
data class Scene3dPickHit(
    val nodeName: String,
    val distance: Float,
    val x: Float,
    val y: Float,
    val z: Float,
)
