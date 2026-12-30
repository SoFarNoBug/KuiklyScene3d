package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.Scene

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: 用字符串 contentId 把 Compose/common 的 [Scene]/[PerspectiveCamera] 桥到原生 KR View。单线程 UI/渲染宿主；不用 JVM synchronized。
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

    /** 宿主侧注入（H5 bridge 解码进本堆）。 */
    fun put(id: String, scene: Scene, camera: PerspectiveCamera) {
        if (id.isEmpty()) return
        map[id] = Entry(scene, camera)
    }

    fun unregister(id: String) {
        map.remove(id)
    }
}
