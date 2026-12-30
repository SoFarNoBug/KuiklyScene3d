@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.experimental.ExperimentalNativeApi::class,
)

package com.jlj.kuiklyscene3dui

import com.jlj.kuiklyscene3d.Scene3dWgpuOhosBridge
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.IntVar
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

@CName("scene3d_ohos_bridge_set_perf_enabled")
fun scene3dOhosBridgeSetPerfEnabled(handle: Long, enabled: Int) {
    Scene3dWgpuOhosBridge.setPerfEnabled(handle, enabled != 0)
}

@CName("scene3d_demo_set_resfile_dir")
fun scene3dDemoSetResfileDir(dir: CPointer<ByteVar>?) {
    val path = dir?.toKString().orEmpty()
    if (path.isNotEmpty()) {
        DemoOhosAssets.init(path)
    }
}

/**
 * @return 1 if a pending sample was written to the out pointers.
 */
@CName("scene3d_ohos_bridge_take_perf")
fun scene3dOhosBridgeTakePerf(
    handle: Long,
    outFps: CPointer<FloatVar>?,
    outFrameMs: CPointer<FloatVar>?,
    outDrawCalls: CPointer<IntVar>?,
    outTris: CPointer<IntVar>?,
): Int {
    val sample = Scene3dWgpuOhosBridge.takePerfSample(handle) ?: return 0
    outFps?.set(0, sample.fps)
    outFrameMs?.set(0, sample.frameMs)
    outDrawCalls?.set(0, sample.drawCalls)
    outTris?.set(0, sample.triangleApprox)
    return 1
}
