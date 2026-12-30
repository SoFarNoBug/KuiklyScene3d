package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.EngineSurfaces
import com.jlj.kmp.scene3d.FramePerfListener
import com.jlj.kmp.scene3d.FramePerfSample
import com.jlj.kmp.scene3d.FramePump
import com.jlj.kmp.scene3d.Mesh
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PointLight
import com.jlj.kmp.scene3d.Scene
import com.jlj.kmp.scene3d.Vec3
import com.jlj.kmp.scene3d.gltf.IrGltfLoader
import com.tencent.kuikly.core.render.web.export.IKuiklyRenderViewExport
import com.tencent.kuikly.core.render.web.ktx.KuiklyRenderCallback
import kotlinx.browser.document
import kotlinx.browser.window
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Uint8Array
import org.w3c.dom.Element
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLElement
import org.w3c.fetch.Response
import kotlin.math.max
import kotlin.math.tan

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: H5 KR Present：canvas → EngineSurfaces + Engine；RAF 覆盖 FramePump。
 */
class KRScene3dSurfaceView : IKuiklyRenderViewExport {
    private val canvas: HTMLCanvasElement = document.createElement("canvas") as HTMLCanvasElement

    private var _contentId: String = ""
    private var _bridgeSceneJson: String = ""
    private var _modelAsset: String = ""
    private var _playing: Boolean = true
    private var _engine: Engine? = null
    private var _creating: Boolean = false
    private var _readyFired: Boolean = false
    private var _onReady: KuiklyRenderCallback? = null
    private var _onError: KuiklyRenderCallback? = null
    private var _onPerf: KuiklyRenderCallback? = null
    private var _onPick: KuiklyRenderCallback? = null
    private var _gesturesEnabled: Boolean = Scene3dSurfaceAttr.DEFAULT_GESTURES
    private var _orbit: com.jlj.kmp.scene3d.OrbitController? = null
    private var _ptrDownX: Double = 0.0
    private var _ptrDownY: Double = 0.0
    private var _ptrLastX: Double = 0.0
    private var _ptrLastY: Double = 0.0
    private var _ptrMoved: Boolean = false
    private var _attached: Boolean = false
    private var _readyPollId: Int = 0
    private var _readyPollAttempts: Int = 0
    private var _lastAppliedBridgeJson: String = ""
    private var _lastLoadedModelAsset: String = ""
    /** 正在加载的 asset；防止 bridge 每帧推送时反复 ++seq 取消未完成的 fetch。 */
    private var _loadingModelAsset: String = ""
    private var _modelLoadSeq: Int = 0
    /** true = 内容来自 bridge decode / modelAsset（分堆拷贝），宿主跑与 Demo 同一套 SceneSpinYAnimator。 */
    private var _contentFromBridge: Boolean = false
    private val _spinAnimator = SceneSpinYAnimator()
    private var _framePump: IntervalFramePump? = null
    /** modelAsset 模式下最近一次 bridge 解码的灯光/相机（不含 AABB 节点）。 */
    private var _bridgeMeta: Pair<Scene, PerspectiveCamera>? = null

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
            Scene3dSurfaceAttr.PROP_MODEL_ASSET -> {
                val next = propValue.toString().trim()
                if (next != _modelAsset) {
                    _modelAsset = next
                    _lastLoadedModelAsset = ""
                    _loadingModelAsset = ""
                    applyBridgeIfNeeded()
                }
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
            Scene3dSurfaceAttr.PROP_SPIN_PHASE -> {
                _spinAnimator.phasePerIndex = propAsFloat(propValue, SceneSpinYAnimator.DEFAULT_PHASE)
                true
            }
            Scene3dSurfaceAttr.PROP_SPIN_SPEED -> {
                _spinAnimator.speedRadPerSec = propAsFloat(propValue, SceneSpinYAnimator.DEFAULT_SPEED)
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
            Scene3dSurfaceEvent.ON_PICK -> {
                _onPick = propValue as? KuiklyRenderCallback
                true
            }
            Scene3dSurfaceAttr.PROP_GESTURES -> {
                _gesturesEnabled = when (propValue) {
                    is Boolean -> propValue
                    is Number -> propValue.toInt() != 0
                    else -> propValue.toString().toIntOrNull()?.let { it != 0 } ?: true
                }
                true
            }
            else -> false
        }
    }

    override fun onAddToParent(parent: Element) {
        _attached = true
        wireGestures()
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
                val pump = IntervalFramePump(
                    isActive = { _playing && _attached },
                    beforeFrame = { dt ->
                        syncCanvasSize()
                        applyBridgeIfNeeded()
                        val entry = Scene3dContentRegistry.get(_contentId) ?: return@IntervalFramePump
                        if (_contentFromBridge) {
                            _spinAnimator.tick(entry.scene, dt)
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
                // ready 回调可能同步改 prop；先 ready 再 start，随后 watchdog 再 arm 一次
                fireReady()
                syncPlaying()
                publishDiag("session-ready", "playing=$_playing attached=$_attached")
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
            publishDiag("pump-start", "playing=$_playing attached=$_attached")
            engine.start()
        } else {
            publishDiag("pump-stop", "playing=$_playing attached=$_attached")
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
        if (_modelAsset.isNotEmpty()) {
            applyBridgeMetaForModelAsset()
            loadModelAssetIfNeeded()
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
        _spinAnimator.reset()
        publishDiag(
            "bridge-ok",
            "id=$_contentId nodes=${decoded.first.nodes.size} lights=${decoded.first.lights.size} jsonLen=${_bridgeSceneJson.length}",
        )
        // 分堆解码后确保泵在跑（ready 回调曾出现 stop 后未再 start）
        syncPlaying()
    }

    /** modelAsset 模式：只吸收 bridge 的 ambient/灯/相机，丢弃 AABB 节点。 */
    private fun applyBridgeMetaForModelAsset() {
        if (_bridgeSceneJson.isEmpty()) return
        if (_bridgeSceneJson == _lastAppliedBridgeJson && _bridgeMeta != null) return
        val decoded = Scene3dBridgeCodec.decode(_bridgeSceneJson)
        if (decoded == null) {
            fireError("BRIDGE_DECODE_FAILED", "bridgeSceneJson decode failed")
            publishDiag("bridge-decode-fail", "len=${_bridgeSceneJson.length}")
            return
        }
        val lightsOnly = Scene(ambient = decoded.first.ambient).also { s ->
            decoded.first.directionalLights.forEach { s.addLight(it) }
            decoded.first.pointLights.forEach { s.addLight(it) }
        }
        _bridgeMeta = lightsOnly to decoded.second
        _lastAppliedBridgeJson = _bridgeSceneJson
        // 已加载真模：同步 ambient/方向光/相机；点光由宿主 AABB 布光，勿被 Demo 近处默认点光盖掉
        val existing = Scene3dContentRegistry.get(_contentId)
        if (existing != null && _lastLoadedModelAsset.isNotEmpty()) {
            val live = existing.scene
            val cam = decoded.second
            live.ambient = decoded.first.ambient
            // environment 跟 Demo；勿强行抬亮（Holm 展厅靠方向光，不是高 ambient）
            live.directionalLights.toList().forEach { live.removeLight(it) }
            decoded.first.directionalLights.forEach { live.addLight(it) }
            // 用相机距离粗估半径，持续保持点光跟模
            val eye = cam.position
            val tgt = cam.target
            val dist = kotlin.math.sqrt(
                (eye.x - tgt.x) * (eye.x - tgt.x) +
                    (eye.y - tgt.y) * (eye.y - tgt.y) +
                    (eye.z - tgt.z) * (eye.z - tgt.z),
            )
            val radius = (dist / 1.35f).coerceAtLeast(0.5f)
            fitHostPointLights(live, tgt, radius)
            Scene3dContentRegistry.put(_contentId, live, cam)
            publishDiag(
                "bridge-meta-sync",
                "id=$_contentId far=${cam.far} pt=${live.pointLights.size} r=$radius",
            )
        } else {
            publishDiag(
                "bridge-meta-ok",
                "id=$_contentId dir=${lightsOnly.directionalLights.size} pt=${lightsOnly.pointLights.size}",
            )
        }
    }

    private fun loadModelAssetIfNeeded() {
        val asset = _modelAsset
        if (_contentId.isEmpty() || asset.isEmpty()) return
        if (asset == _lastLoadedModelAsset && Scene3dContentRegistry.get(_contentId) != null) return
        // bridge JSON 随 spin/灯 每帧变都会进这里；同 asset 已在飞则勿 ++seq 取消。
        if (asset == _loadingModelAsset) return
        _loadingModelAsset = asset
        val seq = ++_modelLoadSeq
        val url = if (asset.startsWith("assets/")) asset else "assets/$asset"
        publishDiag("model-load-start", "url=$url")
        fun clearLoadingIfCurrent() {
            if (seq == _modelLoadSeq && _loadingModelAsset == asset) {
                _loadingModelAsset = ""
            }
        }
        window.fetch(url).then { response ->
            if (seq != _modelLoadSeq) return@then null
            val res = response.unsafeCast<Response>()
            if (!res.ok) {
                clearLoadingIfCurrent()
                fireError("MODEL_LOAD_FAILED", "fetch HTTP ${res.status}: $url")
                publishDiag("model-load-fail", "http=${res.status} url=$url")
                return@then null
            }
            res.arrayBuffer()
        }.then { ab ->
            if (ab == null || seq != _modelLoadSeq) return@then
            val bytes = arrayBufferToByteArray(ab.unsafeCast<ArrayBuffer>())
            waitKmpDracoReady().then {
                if (seq != _modelLoadSeq) return@then
                Scene3dH5GltfImages.withPreloadedDecoders(bytes).then {
                    if (seq != _modelLoadSeq) return@then
                    try {
                        val meta = _bridgeMeta
                        val scene = Scene(ambient = meta?.first?.ambient ?: 0.1f).also { s ->
                            meta?.first?.directionalLights?.forEach { s.addLight(it) }
                            meta?.first?.pointLights?.forEach { s.addLight(it) }
                        }
                        IrGltfLoader().loadInto(scene, bytes)
                        val camera = meta?.second ?: PerspectiveCamera()
                        // 大模（Tokyo）默认 far=100 会被裁光；宿主侧按 AABB 抬 far，不依赖 Demo bridge 时序
                        frameHostCamera(scene, camera)
                        Scene3dContentRegistry.put(_contentId, scene, camera)
                        _lastLoadedModelAsset = asset
                        _loadingModelAsset = ""
                        _contentFromBridge = true
                        _spinAnimator.reset()
                        publishDiag(
                            "model-load-ok",
                            "url=$url nodes=${scene.nodes.size} bytes=${bytes.size} far=${camera.far}",
                        )
                        syncPlaying()
                    } catch (t: Throwable) {
                        clearLoadingIfCurrent()
                        fireError("MODEL_LOAD_FAILED", t.message ?: "IrGltfLoader failed")
                        publishDiag("model-load-fail", "err=${t.message}")
                    } finally {
                        Scene3dH5GltfImages.clearOverride()
                    }
                }.catch { err ->
                    if (seq != _modelLoadSeq) return@catch
                    clearLoadingIfCurrent()
                    Scene3dH5GltfImages.clearOverride()
                    fireError("MODEL_LOAD_FAILED", err.toString())
                    publishDiag("model-load-fail", "err=$err")
                }
            }.catch { err ->
                if (seq != _modelLoadSeq) return@catch
                clearLoadingIfCurrent()
                fireError("MODEL_LOAD_FAILED", err.toString())
                publishDiag("model-load-fail", "err=$err")
            }
        }.catch { err ->
            if (seq != _modelLoadSeq) return@catch
            clearLoadingIfCurrent()
            fireError("MODEL_LOAD_FAILED", err.toString())
            publishDiag("model-load-fail", "err=$err")
        }
    }

    /** Tokyo 等 Draco 网格：等 index.html 挂好 window.__kmpDraco。 */
    private fun waitKmpDracoReady(): kotlin.js.Promise<Unit> {
        return kotlin.js.Promise { resolve, reject ->
            val started = kotlin.js.Date.now()
            fun tick() {
                val st = js(
                    """
                    (function() {
                      var d = (typeof window !== 'undefined') ? window.__kmpDraco : null;
                      if (!d) return 'missing';
                      if (d.error) return 'failed';
                      if (d.ready === true) return 'ready';
                      return 'loading';
                    })()
                    """,
                ) as String
                when (st) {
                    "ready" -> resolve(Unit)
                    "failed" -> reject(
                        IllegalStateException(
                            js(
                                """
                                (function() {
                                  var d = window.__kmpDraco;
                                  return (d && d.error) ? String(d.error) : 'kmp-draco failed';
                                })()
                                """,
                            ) as String,
                        ),
                    )
                    "missing" -> {
                        // 无 Draco 脚本时允许继续（非压缩 glb）；压缩模会在 IrGltfLoader 再报错
                        if (kotlin.js.Date.now() - started > 8000) {
                            resolve(Unit)
                        } else {
                            window.setTimeout({ tick() }, 50)
                        }
                    }
                    else -> {
                        if (kotlin.js.Date.now() - started > 8000) {
                            reject(IllegalStateException("kmp-draco ready timeout"))
                        } else {
                            window.setTimeout({ tick() }, 50)
                        }
                    }
                }
            }
            tick()
        }
    }

    private fun arrayBufferToByteArray(ab: ArrayBuffer): ByteArray {
        val u8 = Uint8Array(ab)
        val len = u8.length
        val out = ByteArray(len)
        val dyn = u8.asDynamic()
        for (i in 0 until len) {
            out[i] = (dyn[i] as Number).toByte()
        }
        return out
    }

    /** 宿主真模 AABB → eye/target/near/far（对齐 Demo frameCameraToScene）。 */
    private fun frameHostCamera(scene: Scene, camera: PerspectiveCamera) {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var any = false
        scene.forEachRenderable { node, world ->
            val mesh = node.mesh ?: return@forEachRenderable
            val v = mesh.vertexInterleaved
            val m = world.m
            var i = 0
            while (i + 2 < v.size) {
                val px = v[i]
                val py = v[i + 1]
                val pz = v[i + 2]
                val x = m[0] * px + m[4] * py + m[8] * pz + m[12]
                val y = m[1] * px + m[5] * py + m[9] * pz + m[13]
                val z = m[2] * px + m[6] * py + m[10] * pz + m[14]
                any = true
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (z < minZ) minZ = z
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
                if (z > maxZ) maxZ = z
                i += Mesh.FLOATS_PER_VERTEX
            }
        }
        if (!any) return
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val radius = max((maxX - minX) * 0.5f, max((maxY - minY) * 0.5f, (maxZ - minZ) * 0.5f))
            .coerceAtLeast(0.5f)
        val dist = (radius * 1.35f) / tan(camera.fovyRadians * 0.5f).coerceAtLeast(0.1f)
        camera.target = Vec3(cx, cy, cz)
        camera.position = Vec3(cx, cy + radius * 0.25f, cz + dist)
        camera.near = max(0.05f, dist * 0.002f).coerceAtMost(radius * 0.05f)
        camera.far = max(100f, dist + radius * 6f)
        // 大模点光须跟 AABB；否则仍停在 Demo 默认近处坐标 → 等于没灯
        fitHostPointLights(scene, Vec3(cx, cy, cz), radius)
    }

    private fun fitHostPointLights(scene: Scene, center: Vec3, radius: Float) {
        val r = radius.coerceAtLeast(1f)
        val span = r * 1.6f
        val range = r * 5f
            val presets = listOf(
            Triple(Vec3(span, r * 0.9f, span), Vec3(1f, 0.82f, 0.55f), 0.8f),
            Triple(Vec3(-span * 0.9f, r * 0.55f, -span * 0.7f), Vec3(0.45f, 0.65f, 1f), 0.45f),
        )
        val existing = scene.pointLights.toList()
        existing.forEach { scene.removeLight(it) }
        presets.forEachIndexed { i, (offset, color, intensity) ->
            val src = existing.getOrNull(i)
            scene.addLight(
                PointLight(
                    position = Vec3(center.x + offset.x, center.y + offset.y, center.z + offset.z),
                    color = src?.color ?: color,
                    intensity = (src?.intensity ?: intensity).coerceAtLeast(intensity),
                    range = range,
                ),
            )
        }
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
        runCatching {
            // JSON 禁止 NaN；缺省键 → Compose optDouble 默认 NaN。
            val payload = mutableMapOf<String, Any>(
                "fps" to sample.fps.toDouble(),
                "frameMs" to sample.frameMs.toDouble(),
                "drawCalls" to sample.drawCalls,
                "triangleApprox" to sample.triangleApprox,
            )
            val gpu = sample.gpuMs.toDouble()
            if (gpu.isFinite()) payload["gpuMs"] = gpu
            _onPerf?.invoke(payload)
        }
    }

    private fun wireGestures() {
        canvas.onpointerdown = { ev ->
            _ptrDownX = ev.offsetX
            _ptrDownY = ev.offsetY
            _ptrLastX = ev.offsetX
            _ptrLastY = ev.offsetY
            _ptrMoved = false
            canvas.setPointerCapture(ev.pointerId)
        }
        canvas.onpointermove = { ev ->
            if (_gesturesEnabled) {
                val dx = ev.offsetX - _ptrLastX
                val dy = ev.offsetY - _ptrLastY
                _ptrLastX = ev.offsetX
                _ptrLastY = ev.offsetY
                if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > 2.0) _ptrMoved = true
                ensureOrbit()?.let { orbit ->
                    orbit.orbit((dx * 0.005).toFloat(), (-dy * 0.005).toFloat())
                    applyOrbit()
                }
            }
        }
        canvas.onpointerup = { ev ->
            val travel = kotlin.math.sqrt(
                (ev.offsetX - _ptrDownX) * (ev.offsetX - _ptrDownX) +
                    (ev.offsetY - _ptrDownY) * (ev.offsetY - _ptrDownY),
            )
            if (!_ptrMoved && travel < 12.0 && _onPick != null) {
                firePickAt(ev.offsetX.toFloat(), ev.offsetY.toFloat())
            }
            runCatching { canvas.releasePointerCapture(ev.pointerId) }
        }
        canvas.onwheel = { ev ->
            if (_gesturesEnabled) {
                ensureOrbit()?.let { orbit ->
                    val factor = if (ev.deltaY > 0) 1.1f else 0.9f
                    orbit.zoom(factor)
                    applyOrbit()
                }
                ev.preventDefault()
            }
        }
    }

    private fun ensureOrbit(): com.jlj.kmp.scene3d.OrbitController? {
        val cam = Scene3dContentRegistry.get(_contentId)?.camera ?: return null
        _orbit?.let { return it }
        val dx = cam.position.x - cam.target.x
        val dy = cam.position.y - cam.target.y
        val dz = cam.position.z - cam.target.z
        val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.2f)
        val yaw = kotlin.math.atan2(dx, dz)
        val pitch = kotlin.math.atan2(dy, kotlin.math.sqrt(dx * dx + dz * dz))
        return com.jlj.kmp.scene3d.OrbitController(
            target = cam.target,
            distance = dist,
            yawRadians = yaw,
            pitchRadians = pitch,
        ).also { _orbit = it }
    }

    private fun applyOrbit() {
        val cam = Scene3dContentRegistry.get(_contentId)?.camera ?: return
        _orbit?.applyTo(cam)
    }

    private fun firePickAt(x: Float, y: Float) {
        val engine = _engine ?: return
        val hit = engine.pick(x, y) ?: return
        val p = hit.worldPoint
        _onPick?.invoke(
            mapOf(
                "nodeName" to hit.node.name,
                "distance" to hit.distance.toDouble(),
                "x" to p.x.toDouble(),
                "y" to p.y.toDouble(),
                "z" to p.z.toDouble(),
            ),
        )
    }

    private fun propAsFloat(propValue: Any, default: Float): Float {
        return when (propValue) {
            is Number -> propValue.toFloat()
            else -> propValue.toString().toFloatOrNull() ?: default
        }
    }

    companion object {
        const val VIEW_NAME: String = Scene3dSurfaceView.VIEW_NAME
        private const val READY_POLL_MS: Int = 50
        private const val READY_POLL_MAX: Int = 100
    }
}

/**
 * setInterval 作 FramePump：H5 上 RAF 链曾被 stop 后无法重 arm；interval 抛错也不断链。
 */
private class IntervalFramePump(
    private val isActive: () -> Boolean,
    private val beforeFrame: (dtSecs: Float) -> Unit,
    private val intervalMs: Int = 16,
) : FramePump {
    private var _onFrame: ((Float) -> Unit)? = null
    private var _timerId: Int = 0
    private var _lastTs: Double = 0.0
    private var _tickCount: Int = 0

    override fun start(onFrame: (dtSecs: Float) -> Unit) {
        _onFrame = onFrame
        if (_timerId != 0) return
        _lastTs = 0.0
        _timerId = window.setInterval({
            val frame = _onFrame ?: return@setInterval
            if (!isActive()) return@setInterval
            val now = kotlin.js.Date.now()
            val dt = if (_lastTs == 0.0) {
                intervalMs / 1000f
            } else {
                ((now - _lastTs) / 1000.0).toFloat().coerceIn(0f, 0.1f)
            }
            _lastTs = now
            try {
                beforeFrame(dt)
                frame(dt)
            } catch (t: dynamic) {
                println("IntervalFramePump: $t")
            }
            _tickCount += 1
            if (_tickCount == 1 || _tickCount % 60 == 0) {
                js(
                    """
                    (function(n) {
                      window.__scene3dDiag = window.__scene3dDiag || [];
                      window.__scene3dDiag.push({ t: Date.now(), stage: 'pump-tick', detail: 'n=' + n });
                      if (window.__scene3dDiag.length > 40) window.__scene3dDiag.shift();
                    })
                    """,
                ).unsafeCast<(Int) -> Unit>()(_tickCount)
            }
        }, intervalMs)
    }

    override fun stop() {
        if (_timerId != 0) {
            window.clearInterval(_timerId)
            _timerId = 0
        }
        _onFrame = null
        _lastTs = 0.0
    }
}
