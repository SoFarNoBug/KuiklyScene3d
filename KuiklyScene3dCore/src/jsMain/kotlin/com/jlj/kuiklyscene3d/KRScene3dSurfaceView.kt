package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.Renderer
import com.jlj.kmp.scene3d.Vec3
import com.jlj.kmp.wgpu.TextureFormat
import com.jlj.kmp.wgpu.surface.GpuSurface
import com.jlj.kmp.wgpu.surface.JsSurfaces
import com.jlj.kmp.wgpu.surface.SurfaceConfiguration
import com.tencent.kuikly.core.render.web.export.IKuiklyRenderViewExport
import com.tencent.kuikly.core.render.web.ktx.KuiklyRenderCallback
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.Element
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLElement

/**
 * H5 KR island: canvas → [JsSurfaces.create] → [Renderer.renderToSurface] RAF pump.
 */
class KRScene3dSurfaceView : IKuiklyRenderViewExport {
    private val canvas: HTMLCanvasElement = document.createElement("canvas") as HTMLCanvasElement
    private val renderer = Renderer()

    private var contentId: String = ""
    private var playing: Boolean = true
    private var gpuSurface: GpuSurface? = null
    private var creating: Boolean = false
    private var readyFired: Boolean = false
    private var rafId: Int = 0
    private var lastTs: Double = 0.0
    private var yawRad: Float = 0f
    private var onReady: KuiklyRenderCallback? = null
    private var onError: KuiklyRenderCallback? = null
    private var attached: Boolean = false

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
            Scene3dSurfaceAttr.PROP_CONTENT_ID -> {
                contentId = propValue.toString()
                ensureSession()
                true
            }
            Scene3dSurfaceAttr.PROP_PLAYING -> {
                playing = when (propValue) {
                    is Boolean -> propValue
                    is Number -> propValue.toInt() != 0
                    else -> propValue.toString().toIntOrNull()?.let { it != 0 } ?: true
                }
                if (playing) schedulePump() else cancelPump()
                true
            }
            Scene3dSurfaceEvent.ON_READY -> {
                onReady = propValue as? KuiklyRenderCallback
                true
            }
            Scene3dSurfaceEvent.ON_ERROR -> {
                onError = propValue as? KuiklyRenderCallback
                true
            }
            else -> false
        }
    }

    override fun onAddToParent(parent: Element) {
        attached = true
        ensureSession()
        schedulePump()
    }

    override fun onRemoveFromParent(parent: Element) {
        attached = false
        cancelPump()
        destroySession()
        if (contentId.isNotEmpty()) {
            Scene3dContentRegistry.unregister(contentId)
        }
    }

    private fun ensureSession() {
        if (!attached || creating || gpuSurface != null) return
        val cssW = canvas.clientWidth.coerceAtLeast(1)
        val cssH = canvas.clientHeight.coerceAtLeast(1)
        val dpr = window.devicePixelRatio.coerceAtLeast(1.0)
        val w = (cssW * dpr).toInt().coerceAtLeast(1)
        val h = (cssH * dpr).toInt().coerceAtLeast(1)
        canvas.width = w
        canvas.height = h
        creating = true
        JsSurfaces.create(
            canvas = canvas,
            width = w,
            height = h,
            requiredFeatures = emptySet(),
            onSuccess = { gpu ->
                creating = false
                gpuSurface = gpu
                fireReady()
                schedulePump()
            },
            onError = { msg ->
                creating = false
                fireError("CREATE_FAILED", msg)
                fireReady()
            },
        )
    }

    private fun destroySession() {
        runCatching { gpuSurface?.surfaceDevice?.destroy() }
        gpuSurface = null
    }

    private fun schedulePump() {
        if (!playing || !attached || rafId != 0) return
        rafId = window.requestAnimationFrame { ts -> onFrame(ts) }
    }

    private fun cancelPump() {
        if (rafId != 0) {
            window.cancelAnimationFrame(rafId)
            rafId = 0
        }
        lastTs = 0.0
    }

    private fun onFrame(ts: Double) {
        rafId = 0
        if (!playing || !attached) return
        val dt = if (lastTs == 0.0) {
            1f / 60f
        } else {
            ((ts - lastTs) / 1000.0).toFloat().coerceIn(0f, 0.1f)
        }
        lastTs = ts
        yawRad += dt * 0.6f
        tick(dt)
        schedulePump()
    }

    private fun tick(dt: Float) {
        val gpu = gpuSurface ?: return
        val entry = Scene3dContentRegistry.get(contentId) ?: return
        entry.scene.nodes.forEachIndexed { index, node ->
            val base = index * 1.2f
            node.rotation = Vec3(0f, yawRad + base, 0f)
        }
        val cssW = canvas.clientWidth.coerceAtLeast(1)
        val cssH = canvas.clientHeight.coerceAtLeast(1)
        val dpr = window.devicePixelRatio.coerceAtLeast(1.0)
        val w = (cssW * dpr).toInt().coerceAtLeast(1)
        val h = (cssH * dpr).toInt().coerceAtLeast(1)
        if (canvas.width != w || canvas.height != h) {
            canvas.width = w
            canvas.height = h
            gpu.configure(SurfaceConfiguration(w, h))
        }
        runCatching {
            renderer.colorFormat = when (gpu.preferredFormat()) {
                TextureFormat.RGBA8_UNORM_SRGB -> TextureFormat.RGBA8_UNORM_SRGB
                else -> TextureFormat.RGBA8_UNORM
            }
            renderer.renderToSurface(entry.scene, entry.camera, gpu)
        }.onFailure { t ->
            fireError("RENDER_FAILED", t.message ?: "renderToSurface failed")
        }
        @Suppress("UNUSED_VARIABLE")
        val unusedDt = dt
    }

    private fun fireReady() {
        if (readyFired) return
        readyFired = true
        onReady?.invoke(emptyMap<String, Any>())
    }

    private fun fireError(code: String, message: String) {
        onError?.invoke(mapOf("code" to code, "message" to message))
    }

    companion object {
        const val VIEW_NAME: String = Scene3dSurfaceView.VIEW_NAME
    }
}
