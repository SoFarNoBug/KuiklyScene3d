@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.experimental.ExperimentalNativeApi::class,
)

package com.jlj.kuiklyscene3dui

import com.jlj.kuiklyscene3d.Scene3dWgpuOhosBridge
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.set
import kotlinx.cinterop.toKString
import kotlin.experimental.ExperimentalNativeApi

/**
 * libshared.so @CName exports for libscene3d_xc dlsym.
 */

private fun writeCString(dst: CPointer<ByteVar>?, cap: Int, value: String): UInt {
    if (dst == null || cap <= 0) return 0u
    val bytes = value.encodeToByteArray()
    val n = minOf(bytes.size, cap - 1)
    for (i in 0 until n) {
        dst[i] = bytes[i]
    }
    dst[n] = 0
    return n.toUInt()
}

@CName("scene3d_ohos_bridge_create")
fun scene3dOhosBridgeCreate(window: COpaquePointer?, width: Int, height: Int): Long =
    Scene3dWgpuOhosBridge.create(window, width, height)

@CName("scene3d_ohos_bridge_destroy")
fun scene3dOhosBridgeDestroy(handle: Long) {
    Scene3dWgpuOhosBridge.destroy(handle)
}

@CName("scene3d_ohos_bridge_tick")
fun scene3dOhosBridgeTick(handle: Long, contentId: CPointer<ByteVar>?, dtSecs: Float): Int {
    val id = contentId?.toKString().orEmpty()
    return if (Scene3dWgpuOhosBridge.tick(handle, id, dtSecs)) 1 else 0
}

@CName("scene3d_ohos_bridge_resize")
fun scene3dOhosBridgeResize(handle: Long, width: Int, height: Int) {
    Scene3dWgpuOhosBridge.resize(handle, width, height)
}

@CName("scene3d_ohos_bridge_last_create_error")
fun scene3dOhosBridgeLastCreateError(buf: CPointer<ByteVar>?, cap: Int): UInt =
    writeCString(buf, cap, Scene3dWgpuOhosBridge.lastCreateError())

@CName("scene3d_ohos_bridge_last_tick_error")
fun scene3dOhosBridgeLastTickError(buf: CPointer<ByteVar>?, cap: Int): UInt =
    writeCString(buf, cap, Scene3dWgpuOhosBridge.lastTickError())

@CName("scene3d_ohos_bridge_backend_id")
fun scene3dOhosBridgeBackendId(handle: Long, buf: CPointer<ByteVar>?, cap: Int): UInt =
    writeCString(buf, cap, Scene3dWgpuOhosBridge.backendId(handle))

@CName("scene3d_ohos_bridge_unregister_content")
fun scene3dOhosBridgeUnregisterContent(contentId: CPointer<ByteVar>?) {
    Scene3dWgpuOhosBridge.unregisterContent(contentId?.toKString().orEmpty())
}
