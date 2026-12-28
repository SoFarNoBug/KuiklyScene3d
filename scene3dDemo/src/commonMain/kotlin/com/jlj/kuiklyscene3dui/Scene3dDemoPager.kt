package com.jlj.kuiklyscene3dui

import androidx.compose.runtime.Composable
import com.jlj.kmp.scene3d.CuboidGeometry
import com.jlj.kmp.scene3d.DirectionalLight
import com.jlj.kmp.scene3d.Engine
import com.jlj.kmp.scene3d.Node
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PhysicallyBasedMaterial
import com.jlj.kmp.scene3d.Vec3
import com.jlj.kuiklyscene3d.Scene3dSurface
import com.jlj.kuiklyscene3dui.base.BasePager
import com.tencent.kuikly.compose.foundation.layout.Box
import com.tencent.kuikly.compose.foundation.layout.fillMaxSize
import com.tencent.kuikly.compose.setContent
import com.tencent.kuikly.compose.ui.Modifier
import com.tencent.kuikly.core.annotations.Page

/**
 * Dogfood: multi-cuboid PBR scene via library [Scene3dSurface].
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
    Box(modifier = Modifier.fillMaxSize()) {
        Scene3dSurface(
            scene = scene,
            camera = camera,
            modifier = Modifier.fillMaxSize(),
            playing = true,
        )
    }
}
