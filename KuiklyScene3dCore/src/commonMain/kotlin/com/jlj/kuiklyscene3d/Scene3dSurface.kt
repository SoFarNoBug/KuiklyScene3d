package com.jlj.kuiklyscene3d

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jlj.kmp.scene3d.FramePerfSample
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.Scene
import com.tencent.kuikly.compose.extension.MakeKuiklyComposeNode
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.base.ComposeAttr
import com.tencent.kuikly.core.base.ComposeEvent
import com.tencent.kuikly.core.base.DeclarativeBaseView
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: Kuikly 声明式节点，对应原生 `KRScene3dSurface`。
 */
class Scene3dSurfaceView : DeclarativeBaseView<Scene3dSurfaceAttr, Scene3dSurfaceEvent>() {
    override fun createAttr(): Scene3dSurfaceAttr = Scene3dSurfaceAttr()
    override fun createEvent(): Scene3dSurfaceEvent = Scene3dSurfaceEvent()
    override fun viewName(): String = VIEW_NAME

    companion object {
        const val VIEW_NAME: String = "KRScene3dSurface"
    }
}

class Scene3dSurfaceAttr : ComposeAttr() {
    fun contentId(id: String): Scene3dSurfaceAttr {
        PROP_CONTENT_ID with id
        return this
    }

    fun playing(value: Boolean): Scene3dSurfaceAttr {
        PROP_PLAYING with if (value) 1 else 0
        return this
    }

    /** H5：Scene/Camera 快照，跨 nativevue2↔h5App 分堆。 */
    fun bridgeSceneJson(json: String): Scene3dSurfaceAttr {
        PROP_BRIDGE_SCENE_JSON with json
        return this
    }

    /** H5 分堆宿主自转相位（与 [SceneSpinYAnimator.phasePerIndex] 对齐）。 */
    fun spinPhasePerIndex(value: Float): Scene3dSurfaceAttr {
        PROP_SPIN_PHASE with value
        return this
    }

    /** H5 分堆宿主自转角速度 rad/s。 */
    fun spinSpeed(value: Float): Scene3dSurfaceAttr {
        PROP_SPIN_SPEED with value
        return this
    }

    /**
     * H5：相对 assets 的 glb 路径（如 `models/SittingBox.glb`）。
     * 非空时宿主自行 fetch + IrGltfLoader，忽略 bridge 节点列表。
     */
    fun modelAsset(path: String): Scene3dSurfaceAttr {
        PROP_MODEL_ASSET with path
        return this
    }

    /** 查看器手势（单指轨道 / 双指捏合 / 双指平移）；默认开（ADR 0003）。 */
    fun gesturesEnabled(value: Boolean): Scene3dSurfaceAttr {
        PROP_GESTURES with if (value) 1 else 0
        return this
    }

    companion object {
        const val PROP_CONTENT_ID = "contentId"
        const val PROP_PLAYING = "playing"
        const val PROP_BRIDGE_SCENE_JSON = "bridgeSceneJson"
        const val PROP_SPIN_PHASE = "spinPhasePerIndex"
        const val PROP_SPIN_SPEED = "spinSpeed"
        const val PROP_MODEL_ASSET = "modelAsset"
        const val PROP_GESTURES = "gesturesEnabled"
        const val DEFAULT_PLAYING = true
        const val DEFAULT_GESTURES = true
    }
}

class Scene3dSurfaceEvent : ComposeEvent() {
    fun onReady(handler: (JSONObject) -> Unit) {
        register(ON_READY) { handler(it as? JSONObject ?: JSONObject()) }
    }

    fun onError(handler: (JSONObject) -> Unit) {
        register(ON_ERROR) { handler(it as? JSONObject ?: JSONObject()) }
    }

    fun onPerf(handler: (JSONObject) -> Unit) {
        register(ON_PERF) { handler(it as? JSONObject ?: JSONObject()) }
    }

    /** 短触拾取（ADR 0003）；字段 nodeName / distance / x / y / z。 */
    fun onPick(handler: (JSONObject) -> Unit) {
        register(ON_PICK) { handler(it as? JSONObject ?: JSONObject()) }
    }

    companion object {
        const val ON_READY = "onReady"
        const val ON_ERROR = "onError"
        const val ON_PERF = "onPerf"
        const val ON_PICK = "onPick"
    }
}

fun ViewContainer<*, *>.Scene3dSurface(init: Scene3dSurfaceView.() -> Unit) {
    addChild(Scene3dSurfaceView(), init)
}

/**
 * Compose 入口：登记 [scene]/[camera]，驱动原生 [KRScene3dSurface] 帧泵。
 * 显式失败（CREATE/RENDER/MODEL_LOAD/BRIDGE_DECODE 等，以及同堆 [errorReport]）默认叠大红字。
 */
@Composable
fun Scene3dSurface(
    scene: Scene,
    camera: PerspectiveCamera,
    modifier: Modifier = Modifier,
    playing: Boolean = true,
    spinPhasePerIndex: Float = SceneSpinYAnimator.DEFAULT_PHASE,
    spinSpeed: Float = SceneSpinYAnimator.DEFAULT_SPEED,
    /** H5 宿主真模路径；同堆端可传但 View 不读。 */
    modelAssetPath: String? = null,
    gesturesEnabled: Boolean = Scene3dSurfaceAttr.DEFAULT_GESTURES,
    /**
     * 同堆业务错误注入（code to message），与原生 onError 共用大红字。
     * 非空则覆盖 banner；传 null 不主动清（避免盖住尚未处理的原生 onError）。
     */
    errorReport: Pair<String, String>? = null,
    onReady: (() -> Unit)? = null,
    onError: ((code: String, message: String) -> Unit)? = null,
    onPerf: ((FramePerfSample) -> Unit)? = null,
    onPick: ((nodeName: String, distance: Float, x: Float, y: Float, z: Float) -> Unit)? = null,
) {
    val contentId = Scene3dContentRegistry.register(scene, camera)
    val bridgeJson = Scene3dBridgeCodec.encode(scene, camera)
    var errorBanner by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(contentId, modelAssetPath) {
        errorBanner = null
    }
    LaunchedEffect(errorReport) {
        val report = errorReport ?: return@LaunchedEffect
        val code = report.first
        val message = report.second
        errorBanner = if (code.isNotEmpty()) "$code\n$message" else message.ifBlank { "UNKNOWN_ERROR" }
    }
    Box(modifier = modifier.fillMaxSize()) {
        MakeKuiklyComposeNode<Scene3dSurfaceView>(
            factory = { Scene3dSurfaceView() },
            modifier = Modifier.fillMaxSize(),
            viewUpdate = { view ->
                view.getViewAttr().apply {
                    // bridge 先于 contentId：H5 宿主可在设 id 时立刻重建
                    bridgeSceneJson(bridgeJson)
                    contentId(contentId)
                    playing(playing)
                    spinPhasePerIndex(spinPhasePerIndex)
                    spinSpeed(spinSpeed)
                    modelAsset(modelAssetPath.orEmpty())
                    gesturesEnabled(gesturesEnabled)
                }
                view.getViewEvent().apply {
                    onReady {
                        errorBanner = null
                        onReady?.invoke()
                    }
                    onError { json ->
                        val code = json.optString("code", "")
                        val message = json.optString("message", "")
                        errorBanner = if (code.isNotEmpty()) "$code\n$message" else message.ifBlank { "UNKNOWN_ERROR" }
                        onError?.invoke(code, message)
                    }
                    onPerf { json ->
                        onPerf?.invoke(
                            FramePerfSample(
                                fps = json.optDouble("fps", 0.0).toFloat(),
                                frameMs = json.optDouble("frameMs", 0.0).toFloat(),
                                drawCalls = json.optInt("drawCalls", 0),
                                triangleApprox = json.optInt("triangleApprox", 0),
                                gpuMs = json.optDouble("gpuMs", Double.NaN).toFloat(),
                            ),
                        )
                    }
                    onPick { json ->
                        onPick?.invoke(
                            json.optString("nodeName", ""),
                            json.optDouble("distance", 0.0).toFloat(),
                            json.optDouble("x", 0.0).toFloat(),
                            json.optDouble("y", 0.0).toFloat(),
                            json.optDouble("z", 0.0).toFloat(),
                        )
                    }
                }
            },
        )
        val banner = errorBanner
        if (banner != null) {
            Text(
                text = banner,
                color = Color.Red,
                fontSize = 20.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xCC000000))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}
