package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jlj.kmp.scene3d.CuboidGeometry
import com.jlj.kmp.scene3d.DirectionalLight
import com.jlj.kmp.scene3d.Node
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PhysicallyBasedMaterial
import com.jlj.kmp.scene3d.PointLight
import com.jlj.kmp.scene3d.Scene
import com.jlj.kmp.scene3d.SpotLight
import com.jlj.kmp.scene3d.Vec3
import com.jlj.kuiklyscene3d.Scene3dSurface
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

/**
 * 灯光/阴影狗粮：固定机位 + 地面；Dir CSM / Spot 2D / Point cube 互斥切换；可关影对照。
 */
@Page("lights", supportInLocal = true)
internal class Scene3dLightsPager : BasePager() {
    private val scene = Scene(ambient = 0.18f, maxLights = 8).apply {
        environment.intensity = 0.7f
        addShadowGroundAndProp(this)
    }
    // 竖屏：相机须在地面 AABB 外，避免大地片穿近裁剪面后铺满屏盖住柱子（A50 GLES）。
    private val camera = PerspectiveCamera(
        position = Vec3(3.2f, 2.8f, 4.6f),
        target = Vec3(0f, 0.55f, 0f),
    )

    override fun willInit() {
        super.willInit()
        val pageScene = scene
        val pageCamera = camera
        setContent {
            Scene3dLightsScreen(scene = pageScene, camera = pageCamera)
        }
    }
}

private enum class ShadowMode(val label: String) {
    Dir("Dir CSM"),
    Spot("Spot"),
    Point("Point"),
}

@Composable
private fun Scene3dLightsScreen(
    scene: Scene,
    camera: PerspectiveCamera,
) {
    val localPager = LocalActivity.current.getPager() as Pager
    val statusBarHeight = LocalActivity.current.pageData.statusBarHeight
    var mode by remember {
        applyShadowMode(scene, ShadowMode.Dir)
        mutableStateOf(ShadowMode.Dir)
    }
    var shadowsOn by remember { mutableStateOf(true) }
    var perfText by remember { mutableStateOf("fps=— frameMs=— gpuMs=— draws=— tris=—") }

    fun refreshLights() {
        applyShadowMode(scene, mode, shadowsOn)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        key(surfaceRemountKey(mode, shadowsOn)) {
            Scene3dSurface(
                scene = scene,
                camera = camera,
                modifier = Modifier.fillMaxSize(),
                playing = true,
                spinSpeed = 0f,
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
                text = "Lights · ${mode.label} shadows=${if (shadowsOn) "ON" else "OFF"}\n" +
                    "$perfText\n期望: 柱+地面可见；Vulkan 上 ON 有接触影，GLES 安全模式无实时影",
                fontSize = 12.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Row(modifier = Modifier.padding(top = 8.dp)) {
                ShadowMode.entries.forEach { option ->
                    ModeChip(option.label, selected = option == mode) {
                        mode = option
                        refreshLights()
                    }
                }
            }
            Row(modifier = Modifier.padding(top = 8.dp)) {
                ModeChip(
                    if (shadowsOn) "Shadows ON" else "Shadows OFF",
                    selected = shadowsOn,
                ) {
                    shadowsOn = !shadowsOn
                    refreshLights()
                }
            }
            Row(modifier = Modifier.padding(top = 8.dp)) {
                NavChip("← Home") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("home", JSONObject())
                }
                NavChip("IBL") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("ibl", JSONObject())
                }
                NavChip("Models") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("models", JSONObject())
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
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 13.sp,
        color = Color.White,
        modifier = Modifier
            .padding(end = 8.dp)
            .background(
                if (selected) Color(0xFF2563EB) else Color(0xFF374151),
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

private fun addShadowGroundAndProp(scene: Scene) {
    // 边长 ≤ 相机距离，避免近裁剪撕裂成全屏三角。
    val groundMesh = CuboidGeometry.create(3.6f, 0.08f, 3.6f)
    scene.addNode(
        Node(
            name = "ground",
            position = Vec3(0f, -0.04f, 0f),
            mesh = groundMesh,
            material = PhysicallyBasedMaterial(
                baseColorFactor = floatArrayOf(0.58f, 0.60f, 0.64f, 1f),
                metallic = 0f,
                roughness = 0.92f,
            ),
        ),
    )
    val prop = CuboidGeometry.create(0.9f, 1.2f, 0.9f)
    scene.addNode(
        Node(
            name = "prop",
            position = Vec3(0f, 0.6f, 0f),
            mesh = prop,
            material = PhysicallyBasedMaterial(
                baseColorFactor = floatArrayOf(0.92f, 0.55f, 0.28f, 1f),
                metallic = 0.05f,
                roughness = 0.4f,
            ),
        ),
    )
}

private fun clearAllLights(scene: Scene) {
    scene.directionalLights.toList().forEach { scene.removeLight(it) }
    scene.pointLights.toList().forEach { scene.removeLight(it) }
    scene.spotLights.toList().forEach { scene.removeLight(it) }
}

private fun applyShadowMode(scene: Scene, mode: ShadowMode, shadowsOn: Boolean = true) {
    clearAllLights(scene)
    val ss = scene.shadowSettings
    ss.enabled = shadowsOn
    ss.directionalEnabled = mode == ShadowMode.Dir
    ss.spotEnabled = mode == ShadowMode.Spot
    ss.pointEnabled = mode == ShadowMode.Point
    when (mode) {
        ShadowMode.Dir -> {
            scene.addLight(
                DirectionalLight(
                    direction = Vec3(-0.35f, -1f, -0.25f).normalized(),
                    color = Vec3(1f, 0.98f, 0.95f),
                    intensity = 1.55f,
                    castShadows = true,
                ),
            )
            // 弱补光，不投影
            scene.addLight(
                PointLight(
                    position = Vec3(2.5f, 2f, 2f),
                    color = Vec3(0.5f, 0.6f, 0.9f),
                    intensity = 0.55f,
                    range = 12f,
                    castShadows = false,
                ),
            )
        }
        ShadowMode.Spot -> {
            scene.addLight(
                DirectionalLight(
                    direction = Vec3(0.2f, -1f, 0.1f).normalized(),
                    color = Vec3(0.4f, 0.45f, 0.55f),
                    intensity = 0.2f,
                    castShadows = false,
                ),
            )
            scene.addLight(
                SpotLight(
                    position = Vec3(1.8f, 4.2f, 1.6f),
                    direction = Vec3(-0.35f, -1f, -0.3f).normalized(),
                    color = Vec3(1f, 0.95f, 0.85f),
                    intensity = 18f,
                    range = 14f,
                    castShadows = true,
                ),
            )
        }
        ShadowMode.Point -> {
            scene.addLight(
                DirectionalLight(
                    direction = Vec3(0.1f, -1f, 0.05f).normalized(),
                    color = Vec3(0.35f, 0.4f, 0.5f),
                    intensity = 0.15f,
                    castShadows = false,
                ),
            )
            scene.addLight(
                PointLight(
                    position = Vec3(0.6f, 2.8f, 0.8f),
                    color = Vec3(1f, 0.9f, 0.75f),
                    intensity = 12f,
                    range = 10f,
                    castShadows = true,
                ),
            )
        }
    }
}
