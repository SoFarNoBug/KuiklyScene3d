package com.jlj.kuiklyscene3dui

import com.jlj.kmp.scene3d.Mat4
import com.jlj.kmp.scene3d.Mesh
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PointLight
import com.jlj.kmp.scene3d.Scene
import com.jlj.kmp.scene3d.Vec3
import kotlin.math.max
import kotlin.math.tan

/**
 * 按可渲染网格 AABB 粗调相机（展厅用）。
 * 大模（如 LittlestTokyo ~600u）须抬 far，否则默认 far=100 整模被裁 → 黑屏。
 */
internal fun frameCameraToScene(
    scene: Scene,
    camera: PerspectiveCamera,
    padding: Float = 1.35f,
) {
    val aabb = computeSceneAabb(scene) ?: return
    val (minX, minY, minZ, maxX, maxY, maxZ) = aabb
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val cz = (minZ + maxZ) * 0.5f
    val hx = (maxX - minX) * 0.5f
    val hy = (maxY - minY) * 0.5f
    val hz = (maxZ - minZ) * 0.5f
    val radius = max(hx, max(hy, hz)).coerceAtLeast(0.5f)
    val target = Vec3(cx, cy, cz)
    val halfFov = camera.fovyRadians * 0.5f
    val dist = (radius * padding) / tan(halfFov).coerceAtLeast(0.1f)
    camera.target = target
    camera.position = Vec3(cx, cy + radius * 0.25f, cz + dist)
    camera.near = max(0.05f, dist * 0.002f).coerceAtMost(radius * 0.05f)
    camera.far = max(100f, dist + radius * 6f)
    fitGalleryPointLights(scene, target, radius)
}

/** 点光跟 AABB 中心/半径走，避免大模只有方向光 + 近处点光打不着。 */
internal fun fitGalleryPointLights(scene: Scene, center: Vec3, radius: Float) {
    val r = radius.coerceAtLeast(1f)
    val span = r * 1.6f
    val range = r * 5f
    val presets = listOf(
        Triple(Vec3(span, r * 0.9f, span), Vec3(1f, 0.82f, 0.55f), 0.8f),
        Triple(Vec3(-span * 0.9f, r * 0.55f, -span * 0.7f), Vec3(0.45f, 0.65f, 1f), 0.45f),
    )
    val existing = scene.pointLights.toList()
    existing.forEach { scene.removeLight(it) }
    presets.forEachIndexed { i, (offset, color, intensity) ->
        val src = existing.getOrNull(i)
        scene.addLight(
            PointLight(
                position = Vec3(center.x + offset.x, center.y + offset.y, center.z + offset.z),
                color = src?.color ?: color,
                intensity = src?.intensity ?: intensity,
                range = range,
            ),
        )
    }
}

private data class Aabb6(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
)

private fun computeSceneAabb(scene: Scene): Aabb6? {
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var minZ = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    var maxZ = Float.NEGATIVE_INFINITY
    var any = false
    scene.forEachRenderable { node, world ->
        val mesh = node.mesh ?: return@forEachRenderable
        accumulateMeshAabb(mesh, world) { x, y, z ->
            any = true
            if (x < minX) minX = x
            if (y < minY) minY = y
            if (z < minZ) minZ = z
            if (x > maxX) maxX = x
            if (y > maxY) maxY = y
            if (z > maxZ) maxZ = z
        }
    }
    if (!any) return null
    return Aabb6(minX, minY, minZ, maxX, maxY, maxZ)
}

private inline fun accumulateMeshAabb(
    mesh: Mesh,
    world: Mat4,
    onPoint: (x: Float, y: Float, z: Float) -> Unit,
) {
    val v = mesh.vertexInterleaved
    val m = world.m
    var i = 0
    while (i + 2 < v.size) {
        val px = v[i]
        val py = v[i + 1]
        val pz = v[i + 2]
        val x = m[0] * px + m[4] * py + m[8] * pz + m[12]
        val y = m[1] * px + m[5] * py + m[9] * pz + m[13]
        val z = m[2] * px + m[6] * py + m[10] * pz + m[14]
        onPoint(x, y, z)
        i += Mesh.FLOATS_PER_VERTEX
    }
}
