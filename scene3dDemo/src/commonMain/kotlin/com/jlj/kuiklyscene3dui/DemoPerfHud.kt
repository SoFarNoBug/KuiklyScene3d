package com.jlj.kuiklyscene3dui

import com.jlj.kmp.scene3d.FramePerfSample

/**
 * Demo HUD：统一 fps / frameMs / gpuMs / draws / tris。
 * gpuMs 有限正数 → 标 OK；NaN/非有限 → 标 NaN（H5 / 无 TIMESTAMP_QUERY 预期）。
 */
internal fun formatPerfHud(sample: FramePerfSample): String {
    val frameMs = ((sample.frameMs * 10f).toInt() / 10f)
    val gpu = sample.gpuMs
    val gpuPart = if (gpu.isFinite() && gpu > 0f) {
        val g = ((gpu * 10f).toInt() / 10f)
        "gpuMs=${g}(OK)"
    } else {
        "gpuMs=NaN"
    }
    return "fps=${sample.fps.toInt()} frameMs=$frameMs $gpuPart " +
        "draws=${sample.drawCalls} tris=${sample.triangleApprox}"
}
