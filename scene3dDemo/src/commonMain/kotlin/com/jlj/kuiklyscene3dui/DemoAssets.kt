package com.jlj.kuiklyscene3dui

/**
 * Demo 侧读打包资产（path 相对 assets 根，如 `models/SittingBox.glb`）。
 */
expect object DemoAssets {
    suspend fun readBytes(path: String): ByteArray
}
