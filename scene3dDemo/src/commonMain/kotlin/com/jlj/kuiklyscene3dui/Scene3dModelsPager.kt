package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jlj.kmp.gltf.GltfDocument
import com.jlj.kmp.scene3d.AnimationClip
import com.jlj.kmp.scene3d.AnimationPlayer
import com.jlj.kmp.scene3d.DirectionalLight
import com.jlj.kmp.scene3d.Environment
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
    // ambient/主光抬高：SittingBox 材质偏暗；GLES 无 cube IBL 时再抬一档保中心 luma。
    private val scene = Scene(ambient = 0.22f).apply {
        environment = Environment.studio(intensity = 1.25f)
        addLight(
            DirectionalLight(
                direction = Vec3(0.35f, -0.85f, -0.4f).normalized(),
                color = Vec3(1f, 0.98f, 0.95f),
                intensity = 2.35f,
                // 影图狗粮在 lights 页；gallery 关影保轮廓亮度。
                castShadows = false,
            ),
        )
        addLight(
            DirectionalLight(
                direction = Vec3(-0.55f, -0.35f, 0.75f).normalized(),
                color = Vec3(0.55f, 0.65f, 0.9f),
                intensity = 1.05f,
            ),
        )
        // 点光仍保留，宿主/AABB 会按大模重布
        addLight(
            PointLight(
                position = Vec3(2.2f, 2.0f, 2.4f),
                color = Vec3(1f, 0.82f, 0.55f),
                intensity = 1.85f,
                range = 14f,
            ),
        )
        addLight(
            PointLight(
                position = Vec3(-2.0f, 1.4f, -1.2f),
                color = Vec3(0.45f, 0.65f, 1f),
                intensity = 1.05f,
                range = 12f,
            ),
        )
    }
    private val camera = PerspectiveCamera(
        position = Vec3(0f, 1.6f, 4.5f),
        target = Vec3(0f, 0.4f, 0f),
        // SittingBox baseColor≈0.06 极暗；负 EV 抬曝光（Renderer packFrame 用 2^(-EV)）。
        exposureEv = -1.6f,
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
    val statusBarHeight = LocalActivity.current.pageData.statusBarHeight
    var model by remember { mutableStateOf(GalleryModel.SittingBox) }
    var status by remember { mutableStateOf("loading…") }
    var loadError by remember { mutableStateOf<Pair<String, String>?>(null) }
    var perfText by remember { mutableStateOf("fps=— frameMs=— gpuMs=— draws=— tris=—") }
    var studioOn by remember { mutableStateOf(true) }
    var animPlaying by remember { mutableStateOf(true) }
    var animNote by remember { mutableStateOf("anim=—") }
    val spin = remember {
        SceneSpinYAnimator(
            phasePerIndex = SceneSpinYAnimator.DEFAULT_PHASE,
            speedRadPerSec = SceneSpinYAnimator.DEFAULT_SPEED,
        )
    }
    var animPlayer by remember { mutableStateOf<AnimationPlayer?>(null) }

    LaunchedEffect(model) {
        loadError = null
        status = "loading ${model.label}…"
        animPlayer = null
        animNote = "anim=—"
        scene.nodes.toList().forEach { scene.removeNode(it) }
        spin.reset()
        try {
            val bytes = DemoAssets.readBytes(model.path)
            prepareGltfImageDecoders(bytes)
            try {
                val loader = IrGltfLoader()
                loader.loadInto(scene, bytes)
                // 竖屏中心裁剪：略收 padding，避免坐姿模只占画面上沿。
                frameCameraToScene(scene, camera, padding = 1.15f)
                // 有动画则挂播放器（蒙皮随 TRS 刷新）
                val doc = runCatching { GltfDocument.parse(bytes) }.getOrNull()
                val anims = doc?.let { loader.loadAnimations(it) }.orEmpty()
                if (anims.isNotEmpty() && scene.nodes.isNotEmpty()) {
                    val root = scene.nodes.first()
                    val player = AnimationPlayer(root)
                    val clip = player.add(AnimationClip(animation = anims.first()))
                    player.play(clip)
                    animPlayer = player
                    animNote = "anim=${anims.first().name.ifBlank { "clip0" }} playing"
                } else {
                    animNote = "anim=none (spin only)"
                }
                status = model.label
            } finally {
                clearGltfImageDecoderOverride()
            }
        } catch (t: Throwable) {
            clearGltfImageDecoderOverride()
            val msg = t.message ?: t::class.simpleName ?: "load failed"
            loadError = "MODEL_LOAD_FAILED" to msg
            status = "MODEL_LOAD_FAILED"
        }
    }

    LaunchedEffect(scene, model, status, animPlaying) {
        if (status.startsWith("ERR") || status.startsWith("loading")) return@LaunchedEffect
        spin.reset()
        while (true) {
            delay(16)
            val player = animPlayer
            if (player != null && animPlaying) {
                player.tick(0.016f)
            } else {
                spin.tick(scene, 0.016f)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        key(surfaceRemountKey(model)) {
            Scene3dSurface(
                scene = scene,
                camera = camera,
                modifier = Modifier.fillMaxSize(),
                playing = true,
                modelAssetPath = model.path,
                errorReport = loadError,
                onError = { code, message ->
                    loadError = code to message
                    status = "$code: $message"
                },
                onPerf = { sample ->
                    perfText = formatPerfHud(sample)
                },
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = (statusBarHeight + 12).dp, start = 12.dp, end = 12.dp, bottom = 12.dp),
        ) {
            Text(
                text = "Models · $status · $animNote · ibl=${if (studioOn) "studio" else "flat"}\n$perfText",
                fontSize = 12.sp,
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
                Text(
                    text = if (studioOn) "IBL ON" else "IBL OFF",
                    fontSize = 13.sp,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(
                            if (studioOn) Color(0xFF2563EB) else Color(0xFF374151),
                            RoundedCornerShape(8.dp),
                        )
                        .clickable {
                            studioOn = !studioOn
                            scene.environment = if (studioOn) {
                                Environment.studio(intensity = 0.85f)
                            } else {
                                Environment(
                                    color = Vec3(0.08f, 0.08f, 0.1f),
                                    intensity = 0.5f,
                                    irradianceRgb = null,
                                    specularCubeFacesRgba = null,
                                )
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
                if (animPlayer != null) {
                    Text(
                        text = if (animPlaying) "Anim ON" else "Anim OFF",
                        fontSize = 13.sp,
                        color = Color.White,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .background(
                                if (animPlaying) Color(0xFF2563EB) else Color(0xFF374151),
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { animPlaying = !animPlaying }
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
                NavChip("IBL") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("ibl", JSONObject())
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
