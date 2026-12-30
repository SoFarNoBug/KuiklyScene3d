package com.jlj.kuiklyscene3d

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.EngineSurfaces
import com.jlj.kmp.scene3d.FramePerfListener
import com.jlj.kmp.scene3d.FramePerfSample
import com.jlj.kmp.scene3d.FramePump
import com.tencent.kuikly.core.render.android.expand.component.KRView
import com.tencent.kuikly.core.render.android.export.KuiklyRenderCallback
import org.json.JSONObject

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: Android KR Present：SurfaceView → EngineSurfaces + Engine；Choreographer 覆盖 FramePump。
 */
class KRScene3dSurfaceView(context: Context) : KRView(context), SurfaceHolder.Callback {
    private val surfaceView = SurfaceView(context)

    private var _contentId: String = ""
    private var _playing: Boolean = true
    private var _engine: Engine? = null
    private var _surfaceWidth: Int = 1
    private var _surfaceHeight: Int = 1
    private var _surfaceValid: Boolean = false
    private var _readyFired: Boolean = false
    private var _onReady: KuiklyRenderCallback? = null
    private var _onError: KuiklyRenderCallback? = null
    private var _onPerf: KuiklyRenderCallback? = null

    private var _renderThread: HandlerThread? = null
    private var _renderHandler: Handler? = null
    private var _framePump: ChoreographerFramePump? = null

    init {
        addView(
            surfaceView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        surfaceView.holder.addCallback(this)
        setBackgroundColor(0xFF0D1117.toInt())
    }

    override fun setProp(propKey: String, propValue: Any): Boolean {
        return when (propKey) {
            Scene3dSurfaceAttr.PROP_CONTENT_ID -> {
                _contentId = propValue.toString()
                true
            }
            Scene3dSurfaceAttr.PROP_BRIDGE_SCENE_JSON -> true
            Scene3dSurfaceAttr.PROP_PLAYING -> {
                _playing = propValue.toString().toIntOrNull()?.let { it != 0 }
                    ?: (propValue as? Boolean ?: true)
                _renderHandler?.post { syncPlaying() }
                true
            }
            Scene3dSurfaceEvent.ON_READY -> {
                _onReady = propValue as? KuiklyRenderCallback
                if (_readyFired) fireReady()
                true
            }
            Scene3dSurfaceEvent.ON_ERROR -> {
                _onError = propValue as? KuiklyRenderCallback
                true
            }
            Scene3dSurfaceEvent.ON_PERF -> {
                _onPerf = propValue as? KuiklyRenderCallback
                _renderHandler?.post { syncPerfListener() }
                true
            }
            else -> super.setProp(propKey, propValue)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        _surfaceValid = true
        ensureRenderThread()
        val s = holder.surface
        val w = surfaceView.width.coerceAtLeast(1)
        val h = surfaceView.height.coerceAtLeast(1)
        _surfaceWidth = w
        _surfaceHeight = h
        _renderHandler?.post { createEngine(s, w, h) }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        _surfaceWidth = width.coerceAtLeast(1)
        _surfaceHeight = height.coerceAtLeast(1)
        _renderHandler?.post {
            _engine?.resize(_surfaceWidth, _surfaceHeight)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        _surfaceValid = false
        _renderHandler?.post { destroyEngine() }
    }

    private fun ensureRenderThread() {
        if (_renderThread != null) return
        val t = HandlerThread("KRScene3dSurface").also { it.start() }
        _renderThread = t
        _renderHandler = Handler(t.looper)
    }

    private fun createEngine(surface: Surface, width: Int, height: Int) {
        destroyEngine()
        val engineSurface = EngineSurfaces.create(surface, width, height)
        if (engineSurface == null) {
            val err = EngineSurfaces.lastCreateError().ifBlank { "EngineSurfaces.create failed" }
            post {
                fireError("CREATE_FAILED", err)
                fireReady()
            }
            return
        }
        val pump = ChoreographerFramePump(
            isActive = { _playing && _surfaceValid },
            beforeFrame = {
                val entry = Scene3dContentRegistry.get(_contentId) ?: return@ChoreographerFramePump
                _engine?.setContent(entry.scene, entry.camera)
            },
        )
        _framePump = pump
        val engine = Engine().also {
            it.framePump = pump
            it.attach(engineSurface)
            it.onRenderError = { t ->
                post { fireError("RENDER_FAILED", t.message ?: "renderToSurface failed") }
            }
        }
        _engine = engine
        syncPerfListener()
        syncPlaying()
        post {
            fireReady()
        }
    }

    private fun syncPlaying() {
        val engine = _engine ?: return
        if (_playing && _surfaceValid) {
            engine.start()
        } else {
            engine.stop()
        }
    }

    private fun syncPerfListener() {
        val engine = _engine ?: return
        engine.perfListener = if (_onPerf != null) {
            FramePerfListener { sample -> post { firePerf(sample) } }
        } else {
            null
        }
    }

    private fun destroyEngine() {
        _engine?.perfListener = null
        _engine?.onRenderError = null
        _engine?.destroy()
        _engine = null
        _framePump = null
    }

    private fun fireReady() {
        if (_readyFired) return
        _readyFired = true
        _onReady?.invoke(JSONObject())
    }

    private fun fireError(code: String, message: String) {
        _onError?.invoke(
            JSONObject().put("code", code).put("message", message),
        )
    }

    private fun firePerf(sample: FramePerfSample) {
        _onPerf?.invoke(
            JSONObject()
                .put("fps", sample.fps.toDouble())
                .put("frameMs", sample.frameMs.toDouble())
                .put("drawCalls", sample.drawCalls)
                .put("triangleApprox", sample.triangleApprox),
        )
    }

    override fun onDetachedFromWindow() {
        _playing = false
        _surfaceValid = false
        val handler = _renderHandler
        val thread = _renderThread
        if (handler != null) {
            handler.post {
                destroyEngine()
                thread?.quitSafely()
            }
        } else {
            thread?.quitSafely()
        }
        _renderThread = null
        _renderHandler = null
        if (_contentId.isNotEmpty()) {
            Scene3dContentRegistry.unregister(_contentId)
        }
        super.onDetachedFromWindow()
    }

    companion object {
        const val VIEW_NAME: String = Scene3dSurfaceView.VIEW_NAME
    }
}

/**
 * Choreographer 作 FramePump：只负责 vsync；渲染仍由 Engine 回调完成。
 */
private class ChoreographerFramePump(
    private val isActive: () -> Boolean,
    private val beforeFrame: () -> Unit,
) : FramePump {
    private var _onFrame: ((Float) -> Unit)? = null
    private var _choreographer: Choreographer? = null
    private var _lastFrameNs: Long = 0L

    private val _callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val frame = _onFrame ?: return
            // 暂停只跳帧，继续挂下一拍，避免 Engine._running 卡死无法重 arm。
            if (isActive()) {
                val dt = if (_lastFrameNs == 0L) {
                    1f / 60f
                } else {
                    ((frameTimeNanos - _lastFrameNs).coerceAtLeast(0L) / 1_000_000_000f)
                        .coerceIn(0f, 0.1f)
                }
                _lastFrameNs = frameTimeNanos
                try {
                    beforeFrame()
                    frame(dt)
                } catch (_: Throwable) {
                    // 单帧失败不杀泵
                }
            }
            if (_onFrame != null) schedule()
        }
    }

    override fun start(onFrame: (dtSecs: Float) -> Unit) {
        _onFrame = onFrame
        _lastFrameNs = 0L
        schedule()
    }

    override fun stop() {
        _choreographer?.removeFrameCallback(_callback)
        _onFrame = null
        _lastFrameNs = 0L
    }

    private fun schedule() {
        if (_onFrame == null) return
        val c = _choreographer ?: Choreographer.getInstance().also { _choreographer = it }
        c.removeFrameCallback(_callback)
        c.postFrameCallback(_callback)
    }
}
