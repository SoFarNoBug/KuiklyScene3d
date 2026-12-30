package com.jlj.kuiklyscene3dui

import com.jlj.kuiklyscene3d.Scene3dH5GltfImages
import kotlinx.coroutines.await

actual suspend fun prepareGltfImageDecoders(glbBytes: ByteArray) {
    Scene3dH5GltfImages.withPreloadedDecoders(glbBytes).await()
}

actual fun clearGltfImageDecoderOverride() {
    Scene3dH5GltfImages.clearOverride()
}
