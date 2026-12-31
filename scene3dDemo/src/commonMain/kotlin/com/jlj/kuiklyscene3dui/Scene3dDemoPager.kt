package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jlj.kmp.gltf.GltfMinimalGlb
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
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: 狗粮主页：IrGltfLoader 真 GLB + 点光 + FramePerf HUD（0.4）。
 */
@Page("home", supportInLocal = true)
internal class Scene3dDemoPager : BasePager() {
    private val scene = Scene(ambient = 0.1f).apply {
        addLight(
            DirectionalLight(
                direction = Vec3(-0.35f, -1f, -0.25f).normalized(),
                color = Vec3(1f, 0.97f, 0.92f),
                intensity = 1.4f,
            ),
        )
        addLight(
            PointLight(
                position = Vec3(1.6f, 1.2f, 1.4f),
                color = Vec3(1f, 0.75f, 0.45f),
                intensity = 2.5f,
                range = 8f,
            ),
        )
        IrGltfLoader().loadInto(this, GltfMinimalGlb.buildHeroCubeGlb())
    }
    private val camera = PerspectiveCamera(
        position = Vec3(0f, 1.4f, 3.6f),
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
    scene: Scene,
    camera: PerspectiveCamera,
) {
    val localPager = LocalActivity.current.getPager() as Pager
    val statusBarHeight = LocalActivity.current.pageData.statusBarHeight
    var perfText by remember { mutableStateOf("fps=— frameMs=— gpuMs=— draws=— tris=—") }

    val spin = remember {
        SceneSpinYAnimator(
            phasePerIndex = SceneSpinYAnimator.DEFAULT_PHASE,
            speedRadPerSec = SceneSpinYAnimator.DEFAULT_SPEED,
        )
    }
    LaunchedEffect(scene) {
        // 同堆端：common tick 写 Scene；H5 宿主另跑同一 Animator（分堆镜像）。
        spin.reset()
        while (true) {
            delay(16)
            spin.tick(scene, 0.016f)
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Scene3dSurface(
            scene = scene,
            camera = camera,
            modifier = Modifier.fillMaxSize(),
            playing = true,
            onPerf = { sample ->
                perfText = formatPerfHud(sample)
            },
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = (statusBarHeight + 12).dp, start = 12.dp, end = 12.dp, bottom = 12.dp),
        ) {
            Text(
                text = perfText,
                fontSize = 13.sp,
                color = Color.White,
                modifier = Modifier
                    .background(Color(0x99000000), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Row(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = "Models",
                    fontSize = 14.sp,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(Color(0xFF0F766E), RoundedCornerShape(8.dp))
                        .clickable {
                            localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                                .openPage("models", JSONObject())
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Text(
                    text = "Lights",
                    fontSize = 14.sp,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(Color(0xFF7C3AED), RoundedCornerShape(8.dp))
                        .clickable {
                            localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                                .openPage("lights", JSONObject())
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Text(
                    text = "IBL",
                    fontSize = 14.sp,
                    color = Color.White,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(Color(0xFFB45309), RoundedCornerShape(8.dp))
                        .clickable {
                            localPager.acquireModule<RouterModule>(RouterModule.MODULE_NAME)
                                .openPage("ibl", JSONObject())
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Text(
                    text = "Perf",
                    fontSize = 14.sp,
                    color = Color.White,
                    modifier = Modifier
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
}
