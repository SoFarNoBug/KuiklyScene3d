@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.EngineSurfaces
import com.jlj.kmp.scene3d.FramePerfListener
import com.jlj.kmp.scene3d.FramePerfSample
import com.jlj.kmp.scene3d.HostDrivenFramePump
import kotlinx.cinterop.COpaquePointer
import kotlinx.coroutines.runBlocking

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: Ohos Present facade：OHNativeWindow* → EngineSurfaces + Engine；宿主 vsync 经 tick 脉冲。
 */
object Scene3dWgpuOhosBridge {
    private class Session(
        val engine: Engine,
        val pump: HostDrivenFramePump,
        var pendingPerf: FramePerfSample? = null,
    )

    private val _sessions = mutableMapOf<Long, Session>()
    private var _seq: Long = 1L
    private var _lastTickError: String = ""

    fun lastCreateError(): String = EngineSurfaces.lastCreateError()

    fun lastTickError(): String = _lastTickError

    fun create(nativeWindow: COpaquePointer?, width: Int, height: Int): Long {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        val surface = runBlocking { EngineSurfaces.create(nativeWindow, w, h) } ?: return 0L
        val pump = HostDrivenFramePump()
        val engine = Engine().also { eng ->
            eng.framePump = pump
            eng.attach(surface)
            eng.onRenderError = { t ->
                _lastTickError = t.message ?: t.toString()
            }
            eng.start()
        }
        val id = _seq++
        _sessions[id] = Session(engine = engine, pump = pump)
        return id
    }

    fun destroy(handle: Long) {
        if (handle == 0L) return
        val session = _sessions.remove(handle) ?: return
        session.engine.perfListener = null
        session.engine.destroy()
    }

    fun resize(handle: Long, width: Int, height: Int) {
        val session = _sessions[handle] ?: return
        session.engine.resize(width.coerceAtLeast(1), height.coerceAtLeast(1))
    }

    fun tick(handle: Long, contentId: String, dtSecs: Float): Boolean {
        val session = _sessions[handle] ?: run {
            _lastTickError = "session missing"
            return false
        }
        val entry = Scene3dContentRegistry.get(contentId) ?: run {
            _lastTickError = "content missing id=$contentId"
            return false
        }
        _lastTickError = ""
        session.engine.setContent(entry.scene, entry.camera)
        session.pump.pulse(dtSecs.coerceIn(0f, 0.1f))
        // onRenderError 可能在 pulse 内写入；有错则让壳侧 FireError
        return _lastTickError.isEmpty()
    }

    fun setPerfEnabled(handle: Long, enabled: Boolean) {
        val session = _sessions[handle] ?: return
        session.engine.perfListener = if (enabled) {
            FramePerfListener { sample ->
                session.pendingPerf = sample
            }
        } else {
            session.pendingPerf = null
            null
        }
    }

    /** @return sample or null. */
    fun takePerfSample(handle: Long): FramePerfSample? {
        val session = _sessions[handle] ?: return null
        val sample = session.pendingPerf ?: return null
        session.pendingPerf = null
        return sample
    }

    fun backendId(handle: Long): String =
        if (_sessions.containsKey(handle)) "wgpu-m0" else "wgpu-blocked"

    fun unregisterContent(contentId: String) {
        if (contentId.isNotEmpty()) {
            Scene3dOrbitSession.invalidate(contentId)
            Scene3dContentRegistry.unregister(contentId)
        }
    }

    fun invalidateOrbit(contentId: String) {
        Scene3dOrbitSession.invalidate(contentId)
    }

    fun orbitByPixels(contentId: String, dxPx: Float, dyPx: Float) {
        Scene3dOrbitSession.orbitByPixels(contentId, dxPx, dyPx)
    }

    fun zoomByFactor(contentId: String, factor: Float) {
        Scene3dOrbitSession.zoomByFactor(contentId, factor)
    }

    fun panByPixels(contentId: String, dxPx: Float, dyPx: Float) {
        Scene3dOrbitSession.panByPixels(contentId, dxPx, dyPx)
    }

    /** 视口像素拾取；先 [Engine.setContent] 再 [Engine.pick]。 */
    fun pick(handle: Long, contentId: String, viewportX: Float, viewportY: Float): Scene3dPickHit? {
        val session = _sessions[handle] ?: return null
        val entry = Scene3dContentRegistry.get(contentId) ?: return null
        session.engine.setContent(entry.scene, entry.camera)
        val hit = session.engine.pick(viewportX, viewportY) ?: return null
        val p = hit.worldPoint
        return Scene3dPickHit(
            nodeName = hit.node.name,
            distance = hit.distance,
            x = p.x,
            y = p.y,
            z = p.z,
        )
    }
}


