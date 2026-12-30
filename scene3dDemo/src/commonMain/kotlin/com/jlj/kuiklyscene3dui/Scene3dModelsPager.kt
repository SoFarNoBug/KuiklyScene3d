package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jlj.kmp.scene3d.DirectionalLight
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PointLight
import com.jlj.kmp.scene3d.Scene
import com.jlj.kmp.scene3d.Vec3
import com.jlj.kmp.scene3d.gltf.IrGltfLoader
import com.jlj.kuiklyscene3d.Scene3dSurface
import com.jlj.kuiklyscene3d.SceneSpinYAnimator
import com.jlj.kuiklyscene3dui.base.BasePager
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
import com.tencent.kuikly.compose.foundation.layout.Row
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.foundation.layout.padding
import com.tencent.kuikly.compose.foundation.shape.RoundedCornerShape
import com.tencent.kuikly.compose.material3.Text
import com.tencent.kuikly.compose.setContent
import com.tencent.kuikly.compose.ui.Alignment
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.compose.ui.graphics.Color
import com.tencent.kuikly.compose.ui.platform.LocalActivity
import com.tencent.kuikly.compose.ui.unit.dp
import com.tencent.kuikly.compose.ui.unit.sp
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.module.RouterModule
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.pager.Pager
import kotlinx.coroutines.delay

/**
 * 真 glb 展厅：SittingBox / LittlestTokyo；H5 经 modelAsset 宿主加载。
 */
@Page("models", supportInLocal = true)
internal class Scene3dModelsPager : BasePager() {
    // 方向对齐 Holm gallery；ambient/主光略抬——无 IBL 时 0.03 偏闷（Tokyo 验过）
    private val scene = Scene(ambient = 0.08f).apply {
        environment.color = Vec3(0f, 0f, 0f)
        addLight(
            DirectionalLight(
                direction = Vec3(0.35f, -0.85f, -0.4f).normalized(),
                color = Vec3(1f, 0.98f, 0.95f),
                intensity = 1.4f,
            ),
        )
        addLight(
            DirectionalLight(
                direction = Vec3(-0.55f, -0.35f, 0.75f).normalized(),
                color = Vec3(0.55f, 0.65f, 0.9f),
                intensity = 0.55f,
            ),
        )
        // 点光仍保留，宿主/AABB 会按大模重布
        addLight(
            PointLight(
                position = Vec3(2.2f, 2.0f, 2.4f),
                color = Vec3(1f, 0.82f, 0.55f),
                intensity = 1.0f,
                range = 14f,
            ),
        )
        addLight(
            PointLight(
                position = Vec3(-2.0f, 1.4f, -1.2f),
                color = Vec3(0.45f, 0.65f, 1f),
                intensity = 0.55f,
                range = 12f,
            ),
        )
    }
    private val camera = PerspectiveCamera(
        position = Vec3(0f, 1.6f, 4.5f),
        target = Vec3(0f, 0.4f, 0f),
    )

    override fun willInit() {
        super.willInit()
        val pageScene = scene
        val pageCamera = camera
        setContent {
            Scene3dModelsScreen(scene = pageScene, camera = pageCamera)
        }
    }
}

private enum class GalleryModel(val label: String, val path: String) {
    SittingBox("SittingBox", "models/SittingBox.glb"),
    LittlestTokyo("LittlestTokyo", "models/LittlestTokyo.glb"),
}

@Composable
private fun Scene3dModelsScreen(
    scene: Scene,
    camera: PerspectiveCamera,
) {
    val localPager = LocalActivity.current.getPager() as Pager
    var model by remember { mutableStateOf(GalleryModel.SittingBox) }
    var status by remember { mutableStateOf("loading…") }
    var perfText by remember { mutableStateOf("fps=— frameMs=— draws=— tris=—") }
    val spin = remember {
        SceneSpinYAnimator(
            phasePerIndex = SceneSpinYAnimator.DEFAULT_PHASE,
            speedRadPerSec = SceneSpinYAnimator.DEFAULT_SPEED,
        )
    }

    LaunchedEffect(model) {
        status = "loading ${model.label}…"
        scene.nodes.toList().forEach { scene.removeNode(it) }
        spin.reset()
        try {
            val bytes = DemoAssets.readBytes(model.path)
            prepareGltfImageDecoders(bytes)
            try {
                IrGltfLoader().loadInto(scene, bytes)
                frameCameraToScene(scene, camera)
                status = model.label
            } finally {
                clearGltfImageDecoderOverride()
            }
        } catch (t: Throwable) {
            clearGltfImageDecoderOverride()
            status = "ERR: ${t.message}"
        }
    }

    LaunchedEffect(scene, model, status) {
        if (status.startsWith("ERR") || status.startsWith("loading")) return@LaunchedEffect
        spin.reset()
        while (true) {
            delay(16)
            spin.tick(scene, 0.016f)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        key(model) {
            Scene3dSurface(
                scene = scene,
                camera = camera,
                modifier = Modifier.fillMaxSize(),
                playing = true,
                modelAssetPath = model.path,
                onError = { code, message ->
                    status = "$code: $message"
                },
                onPerf = { sample ->
                    val ms = ((sample.frameMs * 10f).toInt() / 10f)
                    perfText =
                        "fps=${sample.fps.toInt()} frameMs=${ms} draws=${sample.drawCalls} tris=${sample.triangleApprox}"
                },
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Text(
                text = "Models · $status\n$perfText",
                fontSize = 13.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Row(modifier = Modifier.padding(top = 8.dp)) {
                GalleryModel.entries.forEach { option ->
                    val selected = option == model
                    Text(
                        text = option.label,
                        fontSize = 13.sp,
                        color = Color.White,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .background(
                                if (selected) Color(0xFF2563EB) else Color(0xFF374151),
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { model = option }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
            Row(modifier = Modifier.padding(top = 8.dp)) {
                NavChip("← Home") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("home", JSONObject())
                }
                NavChip("Lights") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("lights", JSONObject())
                }
                NavChip("Perf") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("perf", JSONObject())
                }
            }
        }
    }
}

@Composable
internal fun NavChip(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 13.sp,
        color = Color.White,
        modifier = Modifier
            .padding(end = 8.dp)
            .background(Color(0xFF0F766E), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}
