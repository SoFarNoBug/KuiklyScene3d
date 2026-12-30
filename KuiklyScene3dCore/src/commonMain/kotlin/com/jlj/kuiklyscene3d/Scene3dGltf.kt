package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.GltfLoadException
import com.jlj.kmp.scene3d.GltfLoadOptions
import com.jlj.kmp.scene3d.Scene
import com.jlj.kmp.scene3d.gltf.IrGltfLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * @CreateDate: 2026/12/30
 * @Author: sofarnobug
 * @Description: 一等 glTF 加载（ADR 0003）；Core 依赖合并后的 `kmp-scene-3d-gltf`。
 */
object Scene3dGltf {
    private val loader = IrGltfLoader()

    /**
     * 将 GLB/glTF 字节载入 [scene]（追加）。失败抛 [GltfLoadException]。
     */
    fun loadInto(
        scene: Scene,
        bytes: ByteArray,
        options: GltfLoadOptions = GltfLoadOptions(),
    ) {
        loader.loadInto(scene, bytes, options)
    }

    /** 后台解码后回主线程语义由调用方决定；此处仅切 Default。 */
    suspend fun loadIntoAsync(
        scene: Scene,
        bytes: ByteArray,
        options: GltfLoadOptions = GltfLoadOptions(),
    ) = withContext(Dispatchers.Default) {
        loadInto(scene, bytes, options)
    }
}
