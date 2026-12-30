package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.Mat4
import com.jlj.kmp.scene3d.Scene
import com.jlj.kmp.scene3d.Vec3

/**
 * 四端共用的 Y 自转动画：T · Ry · RS（绕节点自身平移转），禁止 Ry · base 公转。
 */
class SceneSpinYAnimator(
    var phasePerIndex: Float = DEFAULT_PHASE,
    var speedRadPerSec: Float = DEFAULT_SPEED,
) {
    private var yawRad: Float = 0f
    private var baseLocals: List<Mat4>? = null

    fun reset() {
        yawRad = 0f
        baseLocals = null
    }

    fun tick(scene: Scene, dtSecs: Float) {
        val nodes = scene.nodes
        if (nodes.isEmpty()) {
            baseLocals = null
            return
        }
        val bases = baseLocals?.takeIf { it.size == nodes.size } ?: nodes.map { node ->
            node.localTransform?.copy()
                ?: Mat4.trs(node.position, node.rotation, node.scale)
        }.also { baseLocals = it }

        yawRad += dtSecs * speedRadPerSec
        nodes.forEachIndexed { index, node ->
            if (index >= bases.size) return@forEachIndexed
            node.localTransform =
                spinAroundTranslation(bases[index], yawRad + index * phasePerIndex)
        }
    }

    companion object {
        const val DEFAULT_PHASE: Float = 1.2f
        const val DEFAULT_SPEED: Float = 0.6f
        const val PERF_PHASE: Float = 0.15f
        const val PERF_SPEED: Float = 0.5f

        /** base = T·RS 时，输出 T·Ry·RS。 */
        fun spinAroundTranslation(base: Mat4, yawRad: Float): Mat4 {
            val t = Mat4.translation(Vec3(base.m[12], base.m[13], base.m[14]))
            val rs = base.copy()
            rs.m[12] = 0f
            rs.m[13] = 0f
            rs.m[14] = 0f
            val ry = Mat4.rotationEulerYxz(0f, yawRad, 0f)
            return t.multiply(ry.multiply(rs))
        }
    }
}
