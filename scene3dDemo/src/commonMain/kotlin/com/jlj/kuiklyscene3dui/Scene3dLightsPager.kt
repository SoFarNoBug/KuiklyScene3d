package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.jlj.kmp.scene3d.Vec3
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
import kotlin.math.cos
import kotlin.math.sin

/**
 * 多点光狗粮：程序化立方体 + 可增减点光（≤8 总灯槽）。
 */
@Page("lights", supportInLocal = true)
internal class Scene3dLightsPager : BasePager() {
    private val scene = Scene(ambient = 0.06f, maxLights = 8).apply {
        addLight(
            DirectionalLight(
                direction = Vec3(-0.2f, -1f, -0.15f).normalized(),
                color = Vec3(1f, 0.98f, 0.95f),
                intensity = 0.55f,
            ),
        )
        addLightCubes(this)
    }
    private val camera = PerspectiveCamera(
        position = Vec3(0f, 2.4f, 6.5f),
        target = Vec3(0f, 0.3f, 0f),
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

@Composable
private fun Scene3dLightsScreen(
    scene: Scene,
    camera: PerspectiveCamera,
) {
    val localPager = LocalActivity.current.getPager() as Pager
    var pointCount by remember {
        applyPointLights(scene, 4)
        mutableStateOf(4)
    }
    var perfText by remember { mutableStateOf("fps=— frameMs=— draws=— tris=—") }
    val spin = remember {
        SceneSpinYAnimator(
            phasePerIndex = 0.35f,
            speedRadPerSec = 0.45f,
        )
    }

    LaunchedEffect(scene, pointCount) {
        spin.reset()
        while (true) {
            delay(16)
            spin.tick(scene, 0.016f)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        key(pointCount) {
            Scene3dSurface(
                scene = scene,
                camera = camera,
                modifier = Modifier.fillMaxSize(),
                playing = true,
                spinPhasePerIndex = 0.35f,
                spinSpeed = 0.45f,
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
                text = "Lights · points=$pointCount (dir=1)\n$perfText",
                fontSize = 13.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Row(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = "− Point",
                    fontSize = 13.sp,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(Color(0xFF374151), RoundedCornerShape(8.dp))
                        .clickable {
                            val next = (pointCount - 1).coerceAtLeast(1)
                            if (next != pointCount) {
                                applyPointLights(scene, next)
                                pointCount = next
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
                Text(
                    text = "+ Point",
                    fontSize = 13.sp,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(Color(0xFF2563EB), RoundedCornerShape(8.dp))
                        .clickable {
                            // dir(1) + points ≤ 8
                            val next = (pointCount + 1).coerceAtMost(7)
                            if (next != pointCount) {
                                applyPointLights(scene, next)
                                pointCount = next
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            Row(modifier = Modifier.padding(top = 8.dp)) {
                NavChip("← Home") {
                    localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                        .openPage("home", JSONObject())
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

private fun addLightCubes(scene: Scene) {
    val mesh = CuboidGeometry.create(0.85f, 0.85f, 0.85f)
    val placements = listOf(
        Vec3(-1.4f, 0f, 0f) to floatArrayOf(0.85f, 0.35f, 0.3f, 1f),
        Vec3(0f, 0f, 0f) to floatArrayOf(0.9f, 0.9f, 0.88f, 1f),
        Vec3(1.4f, 0f, 0f) to floatArrayOf(0.3f, 0.55f, 0.9f, 1f),
        Vec3(0f, 0f, -1.4f) to floatArrayOf(0.35f, 0.8f, 0.45f, 1f),
        Vec3(0f, 1.2f, 0.6f) to floatArrayOf(0.95f, 0.75f, 0.25f, 1f),
    )
    placements.forEachIndexed { i, (pos, color) ->
        scene.addNode(
            Node(
                name = "lc$i",
                position = pos,
                mesh = mesh,
                material = PhysicallyBasedMaterial(
                    baseColorFactor = color,
                    metallic = if (i % 2 == 0) 0.15f else 0.65f,
                    roughness = if (i % 2 == 0) 0.45f else 0.2f,
                ),
            ),
        )
    }
}

private fun applyPointLights(scene: Scene, count: Int) {
    scene.pointLights.toList().forEach { scene.removeLight(it) }
    val n = count.coerceIn(1, 7)
    for (i in 0 until n) {
        val t = i / n.toFloat()
        val ang = t * 6.2831855f
        val radius = 2.4f + 0.35f * sin(ang * 2f).toFloat()
        scene.addLight(
            PointLight(
                position = Vec3(
                    cos(ang).toFloat() * radius,
                    1.1f + 0.6f * sin(ang * 1.5f).toFloat(),
                    sin(ang).toFloat() * radius,
                ),
                color = Vec3(
                    0.55f + 0.45f * cos(ang).toFloat(),
                    0.45f + 0.4f * sin(ang * 1.3f).toFloat(),
                    0.5f + 0.5f * cos(ang * 0.7f).toFloat(),
                ),
                intensity = 2.2f + i * 0.15f,
                range = 9f,
            ),
        )
    }
}
