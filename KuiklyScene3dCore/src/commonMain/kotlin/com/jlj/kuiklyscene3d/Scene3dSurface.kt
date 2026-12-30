package com.jlj.kuiklyscene3d

import androidx.compose.runtime.Composable
import com.jlj.kmp.scene3d.FramePerfSample
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.Scene
import com.tencent.kuikly.compose.extension.MakeKuiklyComposeNode
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.core.base.ComposeAttr
import com.tencent.kuikly.core.base.ComposeEvent
import com.tencent.kuikly.core.base.DeclarativeBaseView
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject

/**
 * Kuikly declarative node for `KRScene3dSurface`.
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

    companion object {
        const val PROP_CONTENT_ID = "contentId"
        const val PROP_PLAYING = "playing"
        const val PROP_BRIDGE_SCENE_JSON = "bridgeSceneJson"
        const val PROP_SPIN_PHASE = "spinPhasePerIndex"
        const val PROP_SPIN_SPEED = "spinSpeed"
        const val PROP_MODEL_ASSET = "modelAsset"
        const val DEFAULT_PLAYING = true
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

    companion object {
        const val ON_READY = "onReady"
        const val ON_ERROR = "onError"
        const val ON_PERF = "onPerf"
    }
}

fun ViewContainer<*, *>.Scene3dSurface(init: Scene3dSurfaceView.() -> Unit) {
    addChild(Scene3dSurfaceView(), init)
}

/**
 * Compose entry: registers [scene]/[camera], drives native [KRScene3dSurface] frame pump.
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
    onReady: (() -> Unit)? = null,
    onError: ((code: String, message: String) -> Unit)? = null,
    onPerf: ((FramePerfSample) -> Unit)? = null,
) {
    val contentId = Scene3dContentRegistry.register(scene, camera)
    val bridgeJson = Scene3dBridgeCodec.encode(scene, camera)
    MakeKuiklyComposeNode<Scene3dSurfaceView>(
        factory = { Scene3dSurfaceView() },
        modifier = modifier.fillMaxSize(),
        viewUpdate = { view ->
            view.getViewAttr().apply {
                // bridge 先于 contentId：H5 宿主可在设 id 时立刻重建
                bridgeSceneJson(bridgeJson)
                contentId(contentId)
                playing(playing)
                spinPhasePerIndex(spinPhasePerIndex)
                spinSpeed(spinSpeed)
                modelAsset(modelAssetPath.orEmpty())
            }
            view.getViewEvent().apply {
                onReady {
                    onReady?.invoke()
                }
                onError { json ->
                    onError?.invoke(
                        json.optString("code", ""),
                        json.optString("message", ""),
                    )
                }
                onPerf { json ->
                    onPerf?.invoke(
                        FramePerfSample(
                            fps = json.optDouble("fps", 0.0).toFloat(),
                            frameMs = json.optDouble("frameMs", 0.0).toFloat(),
                            drawCalls = json.optInt("drawCalls", 0),
                            triangleApprox = json.optInt("triangleApprox", 0),
                        ),
                    )
                }
            }
        },
    )
}
