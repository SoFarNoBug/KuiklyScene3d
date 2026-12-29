package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.EngineSurfaces
import com.jlj.kmp.scene3d.FramePerfListener
import com.jlj.kmp.scene3d.FramePerfSample
import com.jlj.kmp.scene3d.FramePump
import com.jlj.kmp.scene3d.Vec3
import com.tencent.kuikly.core.render.web.export.IKuiklyRenderViewExport
import com.tencent.kuikly.core.render.web.ktx.KuiklyRenderCallback
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.Element
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLElement

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: H5 KR Present：canvas → EngineSurfaces + Engine；RAF 覆盖 FramePump。
 */
class KRScene3dSurfaceView : IKuiklyRenderViewExport {
    private val canvas: HTMLCanvasElement = document.createElement("canvas") as HTMLCanvasElement

    private var _contentId: String = ""
    private var _bridgeSceneJson: String = ""
    private var _playing: Boolean = true
    private var _engine: Engine? = null
    private var _creating: Boolean = false
    private var _readyFired: Boolean = false
    private var _onReady: KuiklyRenderCallback? = null
    private var _onError: KuiklyRenderCallback? = null
    private var _onPerf: KuiklyRenderCallback? = null
    private var _attached: Boolean = false
    private var _readyPollId: Int = 0
    private var _readyPollAttempts: Int = 0
    private var _lastAppliedBridgeJson: String = ""
    /** true = 内容来自 bridge decode（分堆拷贝），View 内需本地 yaw。 */
    private var _contentFromBridge: Boolean = false
    private var _yawRad: Float = 0f
    private var _framePump: RafFramePump? = null

    init {
        canvas.style.apply {
            width = "100%"
            height = "100%"
            display = "block"
            background = "#0D1117"
        }
    }

    override val ele: HTMLElement
        get() = canvas

    override fun setProp(propKey: String, propValue: Any): Boolean {
        return when (propKey) {
            Scene3dSurfaceAttr.PROP_BRIDGE_SCENE_JSON -> {
                _bridgeSceneJson = propValue.toString()
                applyBridgeIfNeeded()
                true
            }
            Scene3dSurfaceAttr.PROP_CONTENT_ID -> {
                _contentId = propValue.toString()
                applyBridgeIfNeeded()
                ensureSession()
                true
            }
            Scene3dSurfaceAttr.PROP_PLAYING -> {
                _playing = when (propValue) {
                    is Boolean -> propValue
                    is Number -> propValue.toInt() != 0
                    else -> propValue.toString().toIntOrNull()?.let { it != 0 } ?: true
                }
                syncPlaying()
                true
            }
            Scene3dSurfaceEvent.ON_READY -> {
                _onReady = propValue as? KuiklyRenderCallback
                true
            }
            Scene3dSurfaceEvent.ON_ERROR -> {
                _onError = propValue as? KuiklyRenderCallback
                true
            }
            Scene3dSurfaceEvent.ON_PERF -> {
                _onPerf = propValue as? KuiklyRenderCallback
                syncPerfListener()
                true
            }
            else -> false
        }
    }

    override fun onAddToParent(parent: Element) {
        _attached = true
        ensureSession()
        syncPlaying()
    }

    override fun onRemoveFromParent(parent: Element) {
        _attached = false
        cancelReadyPoll()
        destroySession()
        if (_contentId.isNotEmpty()) {
            Scene3dContentRegistry.unregister(_contentId)
        }
    }

    private fun ensureSession() {
        if (!_attached || _creating || _engine != null) return
        when (wgpuReadyState()) {
            WgpuReadyState.LOADING -> {
                scheduleReadyPoll()
                return
            }
            WgpuReadyState.FAILED -> {
                fireError("CREATE_FAILED", wgpuErrorMessage().ifBlank { "kmp-wgpu wasm not ready" })
                fireReady()
                return
            }
            WgpuReadyState.READY -> Unit
        }
        val cssW = canvas.clientWidth.coerceAtLeast(1)
        val cssH = canvas.clientHeight.coerceAtLeast(1)
        val dpr = window.devicePixelRatio.coerceAtLeast(1.0)
        val w = (cssW * dpr).toInt().coerceAtLeast(1)
        val h = (cssH * dpr).toInt().coerceAtLeast(1)
        canvas.width = w
        canvas.height = h
        _creating = true
        EngineSurfaces.create(
            canvas = canvas,
            width = w,
            height = h,
            onSuccess = { surface ->
                _creating = false
                val pump = RafFramePump(
                    isActive = { _playing && _attached },
                    beforeFrame = { dt ->
                        syncCanvasSize()
                        applyBridgeIfNeeded()
                        val entry = Scene3dContentRegistry.get(_contentId) ?: return@RafFramePump
                        if (_contentFromBridge) {
                            _yawRad += dt * 0.6f
                            entry.scene.nodes.forEachIndexed { index, node ->
                                val base = index * 1.2f
                                node.rotation = Vec3(0f, _yawRad + base, 0f)
                            }
                        }
                        _engine?.setContent(entry.scene, entry.camera)
                    },
                )
                _framePump = pump
                _engine = Engine().also {
                    it.framePump = pump
                    it.attach(surface)
                    it.onRenderError = { t ->
                        fireError("RENDER_FAILED", t.message ?: "renderToSurface failed")
                    }
                }
                syncPerfListener()
                fireReady()
                syncPlaying()
            },
            onError = { msg ->
                _creating = false
                fireError("CREATE_FAILED", msg)
                fireReady()
            },
        )
    }

    private fun syncCanvasSize() {
        val cssW = canvas.clientWidth.coerceAtLeast(1)
        val cssH = canvas.clientHeight.coerceAtLeast(1)
        val dpr = window.devicePixelRatio.coerceAtLeast(1.0)
        val w = (cssW * dpr).toInt().coerceAtLeast(1)
        val h = (cssH * dpr).toInt().coerceAtLeast(1)
        if (canvas.width != w || canvas.height != h) {
            canvas.width = w
            canvas.height = h
            _engine?.resize(w, h)
        }
    }

    private fun syncPlaying() {
        val engine = _engine ?: return
        if (_playing && _attached) {
            engine.start()
        } else {
            engine.stop()
        }
    }

    private fun syncPerfListener() {
        val engine = _engine ?: return
        engine.perfListener = if (_onPerf != null) {
            FramePerfListener { sample -> firePerf(sample) }
        } else {
            null
        }
    }

    private fun scheduleReadyPoll() {
        if (_readyPollId != 0) return
        _readyPollAttempts = 0
        _readyPollId = window.setInterval({
            _readyPollAttempts += 1
            when (wgpuReadyState()) {
                WgpuReadyState.READY -> {
                    cancelReadyPoll()
                    ensureSession()
                }
                WgpuReadyState.FAILED -> {
                    cancelReadyPoll()
                    fireError("CREATE_FAILED", wgpuErrorMessage().ifBlank { "kmp-wgpu wasm init failed" })
                    fireReady()
                }
                WgpuReadyState.LOADING -> {
                    if (_readyPollAttempts >= READY_POLL_MAX) {
                        cancelReadyPoll()
                        fireError("CREATE_FAILED", "kmp-wgpu wasm ready timeout")
                        fireReady()
                    }
                }
            }
        }, READY_POLL_MS)
    }

    private fun cancelReadyPoll() {
        if (_readyPollId != 0) {
            window.clearInterval(_readyPollId)
            _readyPollId = 0
        }
        _readyPollAttempts = 0
    }

    private enum class WgpuReadyState { LOADING, READY, FAILED }

    private fun wgpuReadyState(): WgpuReadyState {
        val state = js(
            """
            (function() {
              var rt = (typeof window !== 'undefined') ? window.__kmpWgpu : null;
              if (!rt) return 'loading';
              if (rt.error) return 'failed';
              if (rt.ready === true) return 'ready';
              return 'loading';
            })()
            """,
        ) as String
        return when (state) {
            "ready" -> WgpuReadyState.READY
            "failed" -> WgpuReadyState.FAILED
            else -> WgpuReadyState.LOADING
        }
    }

    private fun wgpuErrorMessage(): String {
        return js(
            """
            (function() {
              var rt = (typeof window !== 'undefined') ? window.__kmpWgpu : null;
              return (rt && rt.error) ? String(rt.error) : '';
            })()
            """,
        ) as String
    }

    private fun destroySession() {
        _engine?.perfListener = null
        _engine?.onRenderError = null
        _engine?.destroy()
        _engine = null
        _framePump = null
    }

    private fun applyBridgeIfNeeded() {
        if (_contentId.isEmpty()) {
            publishDiag("bridge-skip", "idEmpty=true")
            return
        }
        // 同堆：Compose 已 register，优先用同一 Scene 引用（Demo 侧 yaw 生效）
        val existing = Scene3dContentRegistry.get(_contentId)
        if (existing != null && !_contentFromBridge && _lastAppliedBridgeJson.isEmpty()) {
            publishDiag(
                "bridge-hit-registry",
                "id=$_contentId nodes=${existing.scene.nodes.size}",
            )
            return
        }
        if (_bridgeSceneJson.isEmpty()) {
            publishDiag("bridge-skip", "jsonEmpty=true")
            return
        }
        // 分堆 / json 变更：强制 re-put
        if (_bridgeSceneJson == _lastAppliedBridgeJson && existing != null) {
            return
        }
        val decoded = Scene3dBridgeCodec.decode(_bridgeSceneJson)
        if (decoded == null) {
            fireError("BRIDGE_DECODE_FAILED", "bridgeSceneJson decode failed")
            publishDiag("bridge-decode-fail", "len=${_bridgeSceneJson.length}")
            return
        }
        Scene3dContentRegistry.put(_contentId, decoded.first, decoded.second)
        _lastAppliedBridgeJson = _bridgeSceneJson
        _contentFromBridge = true
        publishDiag(
            "bridge-ok",
            "id=$_contentId nodes=${decoded.first.nodes.size} lights=${decoded.first.lights.size} jsonLen=${_bridgeSceneJson.length}",
        )
    }

    private fun publishDiag(stage: String, detail: String) {
        js(
            """
            (function(stage, detail) {
              window.__scene3dDiag = window.__scene3dDiag || [];
              window.__scene3dDiag.push({ t: Date.now(), stage: stage, detail: detail });
              if (window.__scene3dDiag.length > 40) window.__scene3dDiag.shift();
            })
            """,
        ).unsafeCast<(String, String) -> Unit>()(stage, detail)
    }

    private fun fireReady() {
        if (_readyFired) return
        _readyFired = true
        _onReady?.invoke(emptyMap<String, Any>())
    }

    private fun fireError(code: String, message: String) {
        _onError?.invoke(mapOf("code" to code, "message" to message))
    }

    private fun firePerf(sample: FramePerfSample) {
        _onPerf?.invoke(
            mapOf(
                "fps" to sample.fps.toDouble(),
                "frameMs" to sample.frameMs.toDouble(),
                "drawCalls" to sample.drawCalls,
                "triangleApprox" to sample.triangleApprox,
            ),
        )
    }

    companion object {
        const val VIEW_NAME: String = Scene3dSurfaceView.VIEW_NAME
        private const val READY_POLL_MS: Int = 50
        private const val READY_POLL_MAX: Int = 100
    }
}

/**
 * RAF 作 FramePump：只负责 vsync；渲染仍由 Engine 回调完成。
 */
private class RafFramePump(
    private val isActive: () -> Boolean,
    private val beforeFrame: (dtSecs: Float) -> Unit,
) : FramePump {
    private var _onFrame: ((Float) -> Unit)? = null
    private var _rafId: Int = 0
    private var _lastTs: Double = 0.0

    override fun start(onFrame: (dtSecs: Float) -> Unit) {
        _onFrame = onFrame
        _lastTs = 0.0
        schedule()
    }

    override fun stop() {
        if (_rafId != 0) {
            window.cancelAnimationFrame(_rafId)
            _rafId = 0
        }
        _onFrame = null
        _lastTs = 0.0
    }

    private fun schedule() {
        if (_onFrame == null || _rafId != 0) return
        _rafId = window.requestAnimationFrame { ts ->
            _rafId = 0
            if (_onFrame == null) return@requestAnimationFrame
            if (!isActive()) {
                // 暂停：不再 schedule
                return@requestAnimationFrame
            }
            val dt = if (_lastTs == 0.0) {
                1f / 60f
            } else {
                ((ts - _lastTs) / 1000.0).toFloat().coerceIn(0f, 0.1f)
            }
            _lastTs = ts
            beforeFrame(dt)
            _onFrame?.invoke(dt)
            schedule()
        }
    }
}
