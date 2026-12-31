package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jlj.kmp.scene3d.CuboidGeometry
import com.jlj.kmp.scene3d.DirectionalLight
import com.jlj.kmp.scene3d.Environment
import com.jlj.kmp.scene3d.Node
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PhysicallyBasedMaterial
import com.jlj.kmp.scene3d.Scene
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
 * IBL 对照：弱方向光 + 金属/粗糙球；studio cube ON ↔ 纯色 ambient。
 */
@Page("ibl", supportInLocal = true)
internal class Scene3dIblPager : BasePager() {
    private val scene = Scene(ambient = 0.02f).apply {
        shadowSettings.enabled = false
        addLight(
            DirectionalLight(
                direction = Vec3(-0.2f, -1f, -0.15f).normalized(),
                color = Vec3(1f, 0.98f, 0.95f),
                // GLES 无 cube IBL 时过弱会整页近黑；0.85 仍能看出 Studio ON/OFF 环境差。
                intensity = 0.85f,
                castShadows = false,
            ),
        )
        addIblProps(this)
        environment = Environment.studio(intensity = 1.2f)
    }
    private val camera = PerspectiveCamera(
        position = Vec3(0f, 1.35f, 5.8f),
        target = Vec3(0f, 0.5f, 0f),
    )

    override fun willInit() {
        super.willInit()
        val pageScene = scene
        val pageCamera = camera
        setContent {
            Scene3dIblScreen(scene = pageScene, camera = pageCamera)
        }
    }
}

@Composable
private fun Scene3dIblScreen(
    scene: Scene,
    camera: PerspectiveCamera,
) {
    val localPager = LocalActivity.current.getPager() as Pager
    val statusBarHeight = LocalActivity.current.pageData.statusBarHeight
    var studioOn by remember { mutableStateOf(true) }
    var perfText by remember { mutableStateOf("fps=— frameMs=— gpuMs=— draws=— tris=—") }

    fun applyEnv(on: Boolean) {
        scene.environment = if (on) {
            Environment.studio(intensity = 1.2f)
        } else {
            Environment(
                color = Vec3(0.12f, 0.12f, 0.14f),
                intensity = 0.6f,
                irradianceRgb = null,
                specularCubeFacesRgba = null,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        key(surfaceRemountKey(studioOn)) {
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
                text = "IBL · studio=${if (studioOn) "ON" else "OFF"}\n" +
                    "$perfText\n期望: 左金属/右介电可见；Vulkan cube IBL，GLES 用 env 色近似",
                fontSize = 12.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Row(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = if (studioOn) "Studio ON" else "Studio OFF",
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
                            applyEnv(studioOn)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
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
                NavChip("Models") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("models", JSONObject())
                }
            }
        }
    }
}

private fun addIblProps(scene: Scene) {
    // GLES 深度常不可靠：不要铺大地面。小垫片只作接触参考。
    val ground = CuboidGeometry.create(2.6f, 0.05f, 1.2f)
    scene.addNode(
        Node(
            name = "g",
            position = Vec3(0f, -0.025f, 0.35f),
            mesh = ground,
            material = PhysicallyBasedMaterial(
                baseColorFactor = floatArrayOf(0.28f, 0.29f, 0.32f, 1f),
                metallic = 0f,
                roughness = 0.9f,
            ),
        ),
    )
    // 用立方体近似「金属球 / 粗糙球」对照（无球体几何）
    val mesh = CuboidGeometry.create(0.95f, 0.95f, 0.95f)
    scene.addNode(
        Node(
            name = "metal",
            position = Vec3(-0.95f, 0.5f, 0f),
            mesh = mesh,
            material = PhysicallyBasedMaterial(
                baseColorFactor = floatArrayOf(0.95f, 0.95f, 0.97f, 1f),
                metallic = 1f,
                roughness = 0.18f,
            ),
        ),
    )
    scene.addNode(
        Node(
            name = "dielectric",
            position = Vec3(0.95f, 0.5f, 0f),
            mesh = mesh,
            material = PhysicallyBasedMaterial(
                baseColorFactor = floatArrayOf(0.72f, 0.22f, 0.14f, 1f),
                metallic = 0f,
                roughness = 0.55f,
            ),
        ),
    )
}
