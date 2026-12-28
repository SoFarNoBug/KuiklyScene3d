package com.jlj.kuiklyscene3d

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.jlj.kmp.scene3d.Renderer
import com.jlj.kmp.scene3d.Vec3
import com.jlj.kmp.wgpu.TextureFormat
import com.jlj.kmp.wgpu.surface.AndroidSurfaces
import com.jlj.kmp.wgpu.surface.GpuSurface
import com.jlj.kmp.wgpu.surface.SurfaceConfiguration
import com.tencent.kuikly.core.render.android.expand.component.KRView
import com.tencent.kuikly.core.render.android.export.KuiklyRenderCallback
import org.json.JSONObject

/**
 * Android KR island: SurfaceView → [AndroidSurfaces.create] → [Renderer.renderToSurface] outer pump.
 */
class KRScene3dSurfaceView(context: Context) : KRView(context), SurfaceHolder.Callback {
    private val surfaceView = SurfaceView(context)
    private val renderer = Renderer()

    private var contentId: String = ""
    private var playing: Boolean = true
    private var gpuSurface: GpuSurface? = null
    private var surfaceWidth: Int = 1
    private var surfaceHeight: Int = 1
    private var surfaceValid: Boolean = false
    private var readyFired: Boolean = false
    private var onReady: KuiklyRenderCallback? = null
    private var onError: KuiklyRenderCallback? = null

    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null
    private var choreographer: Choreographer? = null
    private var lastFrameNs: Long = 0L
    private var yawRad: Float = 0f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!playing || !surfaceValid) {
                schedulePump()
                return
            }
            val dt = if (lastFrameNs == 0L) {
                1f / 60f
            } else {
                ((frameTimeNanos - lastFrameNs).coerceAtLeast(0L) / 1_000_000_000f).coerceIn(0f, 0.1f)
            }
            lastFrameNs = frameTimeNanos
            yawRad += dt * 0.6f
            renderHandler?.post { tickOnRenderThread() }
            schedulePump()
        }
    }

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
                contentId = propValue.toString()
                true
            }
            Scene3dSurfaceAttr.PROP_PLAYING -> {
                playing = propValue.toString().toIntOrNull()?.let { it != 0 }
                    ?: (propValue as? Boolean ?: true)
                if (playing) schedulePump() else lastFrameNs = 0L
                true
            }
            Scene3dSurfaceEvent.ON_READY -> {
                onReady = propValue as? KuiklyRenderCallback
                if (readyFired) fireReady()
                true
            }
            Scene3dSurfaceEvent.ON_ERROR -> {
                onError = propValue as? KuiklyRenderCallback
                true
            }
            else -> super.setProp(propKey, propValue)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceValid = true
        ensureRenderThread()
        val s = holder.surface
        val w = surfaceView.width.coerceAtLeast(1)
        val h = surfaceView.height.coerceAtLeast(1)
        surfaceWidth = w
        surfaceHeight = h
        renderHandler?.post { createSession(s, w, h) }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        renderHandler?.post {
            gpuSurface?.configure(SurfaceConfiguration(surfaceWidth, surfaceHeight))
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceValid = false
        renderHandler?.post { destroySession() }
    }

    private fun ensureRenderThread() {
        if (renderThread != null) return
        val t = HandlerThread("KRScene3dSurface").also { it.start() }
        renderThread = t
        renderHandler = Handler(t.looper)
    }

    private fun schedulePump() {
        if (!playing) return
        val c = choreographer ?: Choreographer.getInstance().also { choreographer = it }
        c.removeFrameCallback(frameCallback)
        c.postFrameCallback(frameCallback)
    }

    private fun createSession(surface: Surface, width: Int, height: Int) {
        destroySession()
        val gpu = AndroidSurfaces.create(surface, width, height, emptySet())
        if (gpu == null) {
            val err = AndroidSurfaces.lastCreateError().ifBlank { "AndroidSurfaces.create failed" }
            post {
                fireError("CREATE_FAILED", err)
                fireReady()
            }
            return
        }
        gpuSurface = gpu
        post {
            fireReady()
            schedulePump()
        }
    }

    private fun destroySession() {
        runCatching { gpuSurface?.surfaceDevice?.destroy() }
        gpuSurface = null
    }

    private fun tickOnRenderThread() {
        val gpu = gpuSurface ?: return
        val entry = Scene3dContentRegistry.get(contentId) ?: return
        entry.scene.nodes.forEachIndexed { index, node ->
            val base = index * 1.2f
            node.rotation = Vec3(0f, yawRad + base, 0f)
        }
        runCatching {
            renderer.colorFormat = when (gpu.preferredFormat()) {
                TextureFormat.RGBA8_UNORM_SRGB -> TextureFormat.RGBA8_UNORM_SRGB
                else -> TextureFormat.RGBA8_UNORM
            }
            renderer.renderToSurface(entry.scene, entry.camera, gpu)
        }.onFailure { t ->
            post { fireError("RENDER_FAILED", t.message ?: "renderToSurface failed") }
        }
    }

    private fun fireReady() {
        if (readyFired) return
        readyFired = true
        onReady?.invoke(JSONObject())
    }

    private fun fireError(code: String, message: String) {
        onError?.invoke(
            JSONObject().put("code", code).put("message", message),
        )
    }

    override fun onDetachedFromWindow() {
        choreographer?.removeFrameCallback(frameCallback)
        choreographer = null
        renderHandler?.post { destroySession() }
        renderThread?.quitSafely()
        renderThread = null
        renderHandler = null
        if (contentId.isNotEmpty()) {
            Scene3dContentRegistry.unregister(contentId)
        }
        super.onDetachedFromWindow()
    }

    companion object {
        const val VIEW_NAME: String = Scene3dSurfaceView.VIEW_NAME
    }
}
