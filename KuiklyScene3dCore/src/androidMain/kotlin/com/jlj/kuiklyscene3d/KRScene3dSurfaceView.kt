package com.jlj.kuiklyscene3d

import kotlinx.coroutines.runBlocking
import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.EngineSurfaces
import com.jlj.kmp.scene3d.FramePerfListener
import com.jlj.kmp.scene3d.FramePerfSample
import com.jlj.kmp.scene3d.FramePump
import com.jlj.kmp.scene3d.OrbitController
import com.tencent.kuikly.core.render.android.expand.component.KRView
import com.tencent.kuikly.core.render.android.export.KuiklyRenderCallback
import kotlin.math.sqrt
import org.json.JSONObject

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: Android KR Present：SurfaceView → EngineSurfaces + Engine；手势/拾取（ADR 0003）。
 */
class KRScene3dSurfaceView(context: Context) : KRView(context), SurfaceHolder.Callback {
    private val surfaceView = SurfaceView(context)

    private var _contentId: String = ""
    private var _playing: Boolean = true
    private var _gesturesEnabled: Boolean = Scene3dSurfaceAttr.DEFAULT_GESTURES
    private var _engine: Engine? = null
    private var _surfaceWidth: Int = 1
    private var _surfaceHeight: Int = 1
    private var _surfaceValid: Boolean = false
    private var _readyFired: Boolean = false
    private var _onReady: KuiklyRenderCallback? = null
    private var _onError: KuiklyRenderCallback? = null
    private var _onPerf: KuiklyRenderCallback? = null
    private var _onPick: KuiklyRenderCallback? = null

    private var _renderThread: HandlerThread? = null
    private var _renderHandler: Handler? = null
    private var _framePump: ChoreographerFramePump? = null

    private var _orbit: OrbitController? = null
    private var _lastX: Float = 0f
    private var _lastY: Float = 0f
    private var _downX: Float = 0f
    private var _downY: Float = 0f
    private var _moved: Boolean = false
    private var _pointerCount: Int = 0
    private var _lastPanX: Float = 0f
    private var _lastPanY: Float = 0f

    private val _scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (!_gesturesEnabled) return false
                // scaleFactor=current/previous；张开>1。distance↑=画面缩小 → 乘 1/sf。
                // Tokyo「越缩越大」是 maxDistance 夹死，不是方向反了。
                ensureOrbit()?.zoom(1f / detector.scaleFactor.coerceIn(0.5f, 2f))
                applyOrbit()
                return true
            }
        },
    )

    init {
        addView(
            surfaceView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        surfaceView.holder.addCallback(this)
        setBackgroundColor(0xFF0D1117.toInt())
        surfaceView.setOnTouchListener(View.OnTouchListener { _, event -> handleTouch(event) })
    }

    override fun setProp(propKey: String, propValue: Any): Boolean {
        return when (propKey) {
            Scene3dSurfaceAttr.PROP_CONTENT_ID -> {
                _contentId = propValue.toString()
                _orbit = null
                true
            }
            Scene3dSurfaceAttr.PROP_BRIDGE_SCENE_JSON -> true
            Scene3dSurfaceAttr.PROP_PLAYING -> {
                _playing = propValue.toString().toIntOrNull()?.let { it != 0 }
                    ?: (propValue as? Boolean ?: true)
                _renderHandler?.post { syncPlaying() }
                true
            }
            Scene3dSurfaceAttr.PROP_GESTURES -> {
                _gesturesEnabled = propValue.toString().toIntOrNull()?.let { it != 0 }
                    ?: (propValue as? Boolean ?: true)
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
            Scene3dSurfaceEvent.ON_PICK -> {
                _onPick = propValue as? KuiklyRenderCallback
                true
            }
            else -> super.setProp(propKey, propValue)
        }
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        if (!_gesturesEnabled && event.actionMasked != MotionEvent.ACTION_UP) {
            return false
        }
        _scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                _pointerCount = 1
                _downX = event.x
                _downY = event.y
                _lastX = event.x
                _lastY = event.y
                _moved = false
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                _pointerCount = event.pointerCount
                if (_pointerCount >= 2) {
                    _lastPanX = (event.getX(0) + event.getX(1)) * 0.5f
                    _lastPanY = (event.getY(0) + event.getY(1)) * 0.5f
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!_gesturesEnabled) return true
                if (event.pointerCount >= 2) {
                    val cx = (event.getX(0) + event.getX(1)) * 0.5f
                    val cy = (event.getY(0) + event.getY(1)) * 0.5f
                    val dx = cx - _lastPanX
                    val dy = cy - _lastPanY
                    _lastPanX = cx
                    _lastPanY = cy
                    if (!_scaleDetector.isInProgress) {
                        val orbit = ensureOrbit() ?: return true
                        val dist = orbit.distance.coerceAtLeast(0.1f)
                        orbit.pan(-dx * 0.002f * dist, dy * 0.002f * dist)
                        applyOrbit()
                    }
                    _moved = true
                } else if (!_scaleDetector.isInProgress) {
                    val dx = event.x - _lastX
                    val dy = event.y - _lastY
                    _lastX = event.x
                    _lastY = event.y
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > 2f) _moved = true
                    ensureOrbit()?.orbit(dx * 0.005f, -dy * 0.005f)
                    applyOrbit()
                }
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                _pointerCount = event.pointerCount - 1
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val travel = sqrt(
                    (event.x - _downX) * (event.x - _downX) +
                        (event.y - _downY) * (event.y - _downY),
                )
                if (!_moved && travel < TAP_SLOP_PX && _onPick != null) {
                    val x = event.x
                    val y = event.y
                    _renderHandler?.post { firePickAt(x, y) }
                }
                _pointerCount = 0
                return true
            }
        }
        return false
    }

    private fun ensureOrbit(): OrbitController? {
        val cam = Scene3dContentRegistry.get(_contentId)?.camera ?: return null
        _orbit?.let { return it }
        // 大模 framing 距可能 ≫ 默认 maxDistance=80；统一走 createController 抬上限
        return Scene3dOrbitSession.createController(cam).also { _orbit = it }
    }

    private fun applyOrbit() {
        val cam = Scene3dContentRegistry.get(_contentId)?.camera ?: return
        _orbit?.applyTo(cam)
    }

    private fun firePickAt(x: Float, y: Float) {
        val engine = _engine ?: return
        val hit = engine.pick(x, y) ?: return
        val p = hit.worldPoint
        post {
            _onPick?.invoke(
                JSONObject()
                    .put("nodeName", hit.node.name)
                    .put("distance", hit.distance.toDouble())
                    .put("x", p.x.toDouble())
                    .put("y", p.y.toDouble())
                    .put("z", p.z.toDouble()),
            )
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        _surfaceValid = true
        ensureRenderThread()
        // 等 surfaceChanged 拿到真实宽高再建引擎；Created 时常见 0×0。
        val w = surfaceView.width
        val h = surfaceView.height
        if (w > 1 && h > 1) {
            _surfaceWidth = w
            _surfaceHeight = h
            val s = holder.surface
            _renderHandler?.post { createEngine(s, w, h) }
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        _surfaceWidth = w
        _surfaceHeight = h
        val s = holder.surface
        _renderHandler?.post {
            if (_engine == null && _surfaceValid) {
                createEngine(s, w, h)
            } else {
                _engine?.resize(w, h)
            }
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
        val engineSurface = runBlocking { EngineSurfaces.create(surface, width, height) }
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
            onFrameError = { t ->
                post { fireError("RENDER_FAILED", t.message ?: t::class.simpleName ?: "frame failed") }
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
        val json = JSONObject()
            .put("fps", sample.fps.toDouble())
            .put("frameMs", sample.frameMs.toDouble())
            .put("drawCalls", sample.drawCalls)
            .put("triangleApprox", sample.triangleApprox)
        val gpu = sample.gpuMs.toDouble()
        if (gpu.isFinite()) {
            json.put("gpuMs", gpu)
        } else {
            json.put("gpuMs", JSONObject.NULL)
        }
        _onPerf?.invoke(json)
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
        private const val TAP_SLOP_PX = 12f
    }
}

/**
 * Choreographer 作 FramePump：只负责 vsync；渲染仍由 Engine 回调完成。
 */
private class ChoreographerFramePump(
    private val isActive: () -> Boolean,
    private val beforeFrame: () -> Unit,
    private val onFrameError: (Throwable) -> Unit = {},
) : FramePump {
    private var _onFrame: ((Float) -> Unit)? = null
    private var _choreographer: Choreographer? = null
    private var _lastFrameNs: Long = 0L

    private val _callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val frame = _onFrame ?: return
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
                } catch (t: Throwable) {
                    onFrameError(t)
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
