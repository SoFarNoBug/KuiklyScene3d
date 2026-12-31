package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.OrbitController
import com.jlj.kmp.scene3d.PerspectiveCamera
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 同堆端（iOS / Ohos）查看器轨道状态：按 [contentId] 缓存 [OrbitController]，
 * 触点增量语义对齐 Android [KRScene3dSurfaceView]。
 *
 * 大模（Tokyo ~数百 u）初始 framing 距离远大于默认 [OrbitController.maxDistance]=80；
 * 建控制器时须按当前相机距抬高上限，否则首帧 [OrbitController.applyTo] 会把镜头夹进模型。
 */
object Scene3dOrbitSession {
    private val orbits = mutableMapOf<String, OrbitController>()

    fun invalidate(contentId: String) {
        if (contentId.isNotEmpty()) {
            orbits.remove(contentId)
        }
    }

    /** 从当前相机位姿建轨道；min/max 随初始距离缩放。 */
    fun createController(camera: PerspectiveCamera): OrbitController {
        val dx = camera.position.x - camera.target.x
        val dy = camera.position.y - camera.target.y
        val dz = camera.position.z - camera.target.z
        val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.2f)
        val yaw = atan2(dx, dz)
        val pitch = atan2(dy, sqrt(dx * dx + dz * dz))
        return OrbitController(
            target = camera.target,
            distance = dist,
            yawRadians = yaw,
            pitchRadians = pitch,
            minDistance = (dist * 0.05f).coerceAtLeast(0.05f),
            maxDistance = max(dist * 4f, 80f),
        )
    }

    fun orbitByPixels(contentId: String, dxPx: Float, dyPx: Float) {
        val orbit = ensure(contentId) ?: return
        orbit.orbit(dxPx * 0.005f, -dyPx * 0.005f)
        apply(contentId, orbit)
    }

    fun zoomByFactor(contentId: String, factor: Float) {
        val orbit = ensure(contentId) ?: return
        // 对齐 Android ScaleGestureDetector：单帧系数夹在 [0.5, 2]
        orbit.zoom(factor.coerceIn(0.5f, 2f))
        apply(contentId, orbit)
    }

    fun panByPixels(contentId: String, dxPx: Float, dyPx: Float) {
        val orbit = ensure(contentId) ?: return
        val dist = orbit.distance.coerceAtLeast(0.1f)
        orbit.pan(-dxPx * 0.002f * dist, dyPx * 0.002f * dist)
        apply(contentId, orbit)
    }

    private fun ensure(contentId: String): OrbitController? {
        if (contentId.isEmpty()) return null
        orbits[contentId]?.let { return it }
        val cam = Scene3dContentRegistry.get(contentId)?.camera ?: return null
        return createController(cam).also { orbits[contentId] = it }
    }

    private fun apply(contentId: String, orbit: OrbitController) {
        val cam = Scene3dContentRegistry.get(contentId)?.camera ?: return
        orbit.applyTo(cam)
    }
}
