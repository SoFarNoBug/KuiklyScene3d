package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.Scene

/**
 * Bridges Compose/common [Scene]/[PerspectiveCamera] into native KR views via string contentId.
 * Single-threaded UI / render hosts; no JVM-only synchronized.
 */
object Scene3dContentRegistry {
    private var seq = 1
    private val map = LinkedHashMap<String, Entry>()

    data class Entry(
        val scene: Scene,
        val camera: PerspectiveCamera,
    )

    fun register(scene: Scene, camera: PerspectiveCamera): String {
        for ((id, e) in map) {
            if (e.scene === scene && e.camera === camera) return id
        }
        val id = "s3d-${seq++}"
        map[id] = Entry(scene, camera)
        return id
    }

    fun get(id: String): Entry? = map[id]

    /** Host-side inject (H5 bridge decode into local heap). */
    fun put(id: String, scene: Scene, camera: PerspectiveCamera) {
        if (id.isEmpty()) return
        map[id] = Entry(scene, camera)
    }

    fun unregister(id: String) {
        map.remove(id)
    }
}
