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
import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.Node
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PhysicallyBasedMaterial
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
 * Thin perf dogfood: S0 clear / S1_9 / S1_36 cubes; HUD via onPerf (ADR 0005).
 */
@Page("perf", supportInLocal = true)
internal class Scene3dPerfPager : BasePager() {
    private val engine = Engine()
    private val scene = engine.createScene(ambient = 0.18f).apply {
        addLight(
            DirectionalLight(
                direction = Vec3(-0.35f, -1f, -0.25f),
                color = Vec3(1f, 0.98f, 0.95f),
                intensity = 1.75f,
            ),
        )
    }
    // S1 36 外圈约 ±2.7；拉远避免竖屏裁切/GLES 深度失效时整屏近黑。
    private val camera = PerspectiveCamera(
        position = Vec3(0f, 3.2f, 11f),
        target = Vec3(0f, 0f, 0f),
    )

    override fun willInit() {
        super.willInit()
        val pageScene = scene
        val pageCamera = camera
        setContent {
            Scene3dPerfScreen(scene = pageScene, camera = pageCamera)
        }
    }
}

private enum class PerfLoad(val label: String) {
    S0("S0 空场"),
    S1_9("S1 9"),
    S1_36("S1 36"),
}

@Composable
private fun Scene3dPerfScreen(
    scene: Scene,
    camera: PerspectiveCamera,
) {
    val localPager = LocalActivity.current.getPager() as Pager
    val statusBarHeight = LocalActivity.current.pageData.statusBarHeight
    var load by remember {
        applyPerfLoad(scene, PerfLoad.S1_9)
        mutableStateOf(PerfLoad.S1_9)
    }
    var perfText by remember { mutableStateOf("fps=— frameMs=— gpuMs=— draws=— tris=—") }
    val spin = remember {
        SceneSpinYAnimator(
            phasePerIndex = SceneSpinYAnimator.PERF_PHASE,
            speedRadPerSec = SceneSpinYAnimator.PERF_SPEED,
        )
    }

    LaunchedEffect(scene, load) {
        // 同堆端 tick；负载切换后重采 base。H5 宿主用同一 phase/speed prop。
        spin.reset()
        if (load == PerfLoad.S0) return@LaunchedEffect
        while (true) {
            delay(16)
            spin.tick(scene, 0.016f)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // H5 分堆须按负载重建 View；Android/原生同 Scene 引用，禁止拆 Surface。
        key(surfaceRemountKey(load)) {
            Scene3dSurface(
                scene = scene,
                camera = camera,
                modifier = Modifier.fillMaxSize(),
                playing = true,
                spinPhasePerIndex = SceneSpinYAnimator.PERF_PHASE,
                spinSpeed = SceneSpinYAnimator.PERF_SPEED,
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
                text = "Perf · ${load.label}\n$perfText\n期望: Vulkan/有 TIMESTAMP 时 gpuMs>0；GLES/H5 可 NaN",
                fontSize = 12.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Row(modifier = Modifier.padding(top = 8.dp)) {
                PerfLoad.entries.forEach { option ->
                    val selected = option == load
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
                            .clickable {
                                applyPerfLoad(scene, option)
                                load = option
                            }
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
            }
        }
    }
}

private fun applyPerfLoad(scene: Scene, load: PerfLoad) {
    scene.nodes.toList().forEach { scene.removeNode(it) }
    when (load) {
        PerfLoad.S0 -> Unit
        PerfLoad.S1_9 -> addCubeGrid(scene, count = 9, spacing = 1.35f)
        // 略收间距：6×6 过大时竖屏+GLES 易裁切/糊成近黑。
        PerfLoad.S1_36 -> addCubeGrid(scene, count = 36, spacing = 0.95f)
    }
}

private fun addCubeGrid(scene: Scene, count: Int, spacing: Float) {
    val side = when (count) {
        9 -> 3
        36 -> 6
        else -> {
            var s = 1
            while (s * s < count) s++
            s
        }
    }
    val mesh = CuboidGeometry.create(0.7f, 0.7f, 0.7f)
    val half = (side - 1) * spacing * 0.5f
    // GLES 无 cube IBL：高 metallic 近黑；perf 网格用低金属保证可见。
    val palette = Array(4) { i ->
        val t = i / 3f
        PhysicallyBasedMaterial(
            baseColorFactor = floatArrayOf(
                0.45f + 0.45f * t,
                0.40f + 0.35f * (1f - t),
                0.50f + 0.25f * sin(t * 6.28f).toFloat(),
                1f,
            ),
            metallic = 0.08f,
            roughness = 0.35f + 0.4f * t,
        )
    }
    var index = 0
    for (z in 0 until side) {
        for (x in 0 until side) {
            if (index >= count) return
            scene.addNode(
                Node(
                    name = "c$index",
                    position = Vec3(x * spacing - half, 0f, z * spacing - half),
                    mesh = mesh,
                    material = palette[index % palette.size],
                ),
            )
            index++
        }
    }
}
