package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jlj.kmp.scene3d.CuboidGeometry
import com.jlj.kmp.scene3d.DirectionalLight
import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.Node
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PhysicallyBasedMaterial
import com.jlj.kmp.scene3d.Vec3
import com.jlj.kuiklyscene3d.Scene3dSurface
import com.jlj.kuiklyscene3dui.base.BasePager
import com.tencent.kuikly.compose.foundation.background
import com.tencent.kuikly.compose.foundation.clickable
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.Column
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
 * Dogfood: multi-cuboid PBR scene via library [Scene3dSurface] + FramePerf HUD.
 */
@Page("home", supportInLocal = true)
internal class Scene3dDemoPager : BasePager() {
    private val engine = Engine()
    private val scene = engine.createScene(ambient = 0.12f).apply {
        addLight(
            DirectionalLight(
                direction = Vec3(-0.4f, -1f, -0.3f),
                color = Vec3(1f, 0.95f, 0.9f),
                intensity = 1.2f,
            ),
        )
        addNode(
            Node(
                name = "metal",
                position = Vec3(-1.2f, 0f, 0f),
                mesh = CuboidGeometry.create(0.9f, 0.9f, 0.9f),
                material = PhysicallyBasedMaterial(
                    baseColorFactor = floatArrayOf(0.85f, 0.75f, 0.55f, 1f),
                    metallic = 0.9f,
                    roughness = 0.25f,
                ),
            ),
        )
        addNode(
            Node(
                name = "plastic",
                position = Vec3(0.2f, 0.2f, -0.6f),
                mesh = CuboidGeometry.create(0.7f, 1.1f, 0.7f),
                material = PhysicallyBasedMaterial(
                    baseColorFactor = floatArrayOf(0.2f, 0.55f, 0.95f, 1f),
                    metallic = 0.05f,
                    roughness = 0.45f,
                ),
            ),
        )
        addNode(
            Node(
                name = "matte",
                position = Vec3(1.3f, -0.15f, 0.4f),
                mesh = CuboidGeometry.create(0.8f, 0.6f, 0.8f),
                material = PhysicallyBasedMaterial(
                    baseColorFactor = floatArrayOf(0.75f, 0.25f, 0.3f, 1f),
                    metallic = 0.0f,
                    roughness = 0.85f,
                ),
            ),
        )
    }
    private val camera = PerspectiveCamera(
        position = Vec3(0f, 1.4f, 4.2f),
        target = Vec3(0f, 0f, 0f),
    )

    override fun willInit() {
        super.willInit()
        val pageScene = scene
        val pageCamera = camera
        setContent {
            Scene3dDemoScreen(scene = pageScene, camera = pageCamera)
        }
    }
}

@Composable
private fun Scene3dDemoScreen(
    scene: com.jlj.kmp.scene3d.Scene,
    camera: PerspectiveCamera,
) {
    val localPager = LocalActivity.current.getPager() as Pager
    var perfText by remember { mutableStateOf("fps=— frameMs=— draws=— tris=—") }

    // 同堆：直接改 Scene（勿用 Compose state，避免每帧重编码 bridgeJson）
    // H5 分堆：View 内见 bridge 拷贝上的本地 yaw（KRScene3dSurfaceView.js）
    LaunchedEffect(scene) {
        var yawRad = 0f
        while (true) {
            delay(16)
            yawRad += 0.016f * 0.6f
            scene.nodes.forEachIndexed { index, node ->
                val base = index * 1.2f
                node.rotation = Vec3(0f, yawRad + base, 0f)
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Scene3dSurface(
            scene = scene,
            camera = camera,
            modifier = Modifier.fillMaxSize(),
            playing = true,
            onPerf = { sample ->
                val ms = ((sample.frameMs * 10f).toInt() / 10f)
                perfText =
                    "fps=${sample.fps.toInt()} frameMs=${ms} draws=${sample.drawCalls} tris=${sample.triangleApprox}"
            },
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Text(
                text = perfText,
                fontSize = 13.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Text(
                text = "Perf 压测页 →",
                fontSize = 14.sp,
                color = Color.White,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .background(Color(0xFF2563EB), RoundedCornerShape(8.dp))
                    .clickable {
                        localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                            .openPage("perf", JSONObject())
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}
