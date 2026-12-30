package com.jlj.kuiklyscene3d

import com.jlj.kmp.scene3d.CuboidGeometry
import com.jlj.kmp.scene3d.DirectionalLight
import com.jlj.kmp.scene3d.Mat4
import com.jlj.kmp.scene3d.Mesh
import com.jlj.kmp.scene3d.Node
import com.jlj.kmp.scene3d.PerspectiveCamera
import com.jlj.kmp.scene3d.PhysicallyBasedMaterial
import com.jlj.kmp.scene3d.PointLight
import com.jlj.kmp.scene3d.Scene
import com.jlj.kmp.scene3d.Vec3

/**
 * @CreateDate: 2026/12/29
 * @Author: sofarnobug
 * @Description: H5 NVI 桥：跨堆序列化 Scene/Camera。
 * 网格仍近似为 cuboid AABB；支持点光、localTransform、子节点。
 */
object Scene3dBridgeCodec {
    fun encode(scene: Scene, camera: PerspectiveCamera): String {
        val sb = StringBuilder(512)
        sb.append('{')
        sb.append("\"a\":").append(scene.ambient).append(',')
        sb.append("\"c\":{")
        appendVec3(sb, "p", camera.position).append(',')
        appendVec3(sb, "t", camera.target).append(',')
        appendVec3(sb, "u", camera.up).append(',')
        sb.append("\"f\":").append(camera.fovyRadians).append(',')
        sb.append("\"n\":").append(camera.near).append(',')
        sb.append("\"F\":").append(camera.far)
        sb.append("},")
        sb.append("\"L\":[")
        scene.directionalLights.forEachIndexed { i, light ->
            if (i > 0) sb.append(',')
            sb.append('{')
            appendVec3(sb, "d", light.direction).append(',')
            appendVec3(sb, "c", light.color).append(',')
            sb.append("\"i\":").append(light.intensity)
            sb.append('}')
        }
        sb.append("],")
        sb.append("\"P\":[")
        scene.pointLights.forEachIndexed { i, light ->
            if (i > 0) sb.append(',')
            sb.append('{')
            appendVec3(sb, "p", light.position).append(',')
            appendVec3(sb, "c", light.color).append(',')
            sb.append("\"i\":").append(light.intensity).append(',')
            sb.append("\"r\":").append(light.range)
            sb.append('}')
        }
        sb.append("],")
        sb.append("\"N\":[")
        scene.nodes.forEachIndexed { i, node ->
            if (i > 0) sb.append(',')
            encodeNode(sb, node)
        }
        sb.append(']')
        sb.append('}')
        return sb.toString()
    }

    fun decode(json: String): Pair<Scene, PerspectiveCamera>? {
        if (json.isBlank()) return null
        return runCatching {
            val root = parseObject(json) ?: return null
            val ambient = root.num("a") ?: 0.08f
            val camObj = root.obj("c") ?: return null
            val camera = PerspectiveCamera(
                position = camObj.vec3("p") ?: Vec3(0f, 1.5f, 4f),
                target = camObj.vec3("t") ?: Vec3.ZERO,
                up = camObj.vec3("u") ?: Vec3.UP,
                fovyRadians = camObj.num("f") ?: cameraDefaultFovy(),
                near = camObj.num("n") ?: 0.1f,
                far = camObj.num("F") ?: 100f,
            )
            val scene = Scene(ambient = ambient)
            root.arr("L")?.forEach { item ->
                val o = item as? JsObj ?: return@forEach
                scene.addLight(
                    DirectionalLight(
                        direction = o.vec3("d") ?: Vec3(0f, -1f, -0.3f),
                        color = o.vec3("c") ?: Vec3(1f, 1f, 1f),
                        intensity = o.num("i") ?: 1f,
                    ),
                )
            }
            root.arr("P")?.forEach { item ->
                val o = item as? JsObj ?: return@forEach
                scene.addLight(
                    PointLight(
                        position = o.vec3("p") ?: Vec3.ZERO,
                        color = o.vec3("c") ?: Vec3(1f, 1f, 1f),
                        intensity = o.num("i") ?: 1f,
                        range = o.num("r") ?: 10f,
                    ),
                )
            }
            root.arr("N")?.forEach { item ->
                val o = item as? JsObj ?: return@forEach
                decodeNode(o)?.let { scene.addNode(it) }
            }
            scene to camera
        }.getOrNull()
    }

    private fun encodeNode(sb: StringBuilder, node: Node) {
        sb.append('{')
        sb.append("\"name\":").append(jsonString(node.name)).append(',')
        appendVec3(sb, "p", node.position).append(',')
        appendVec3(sb, "r", node.rotation).append(',')
        appendVec3(sb, "s", node.scale).append(',')
        val lt = node.localTransform
        if (lt != null) {
            sb.append("\"M\":[")
            for (i in 0 until 16) {
                if (i > 0) sb.append(',')
                sb.append(lt.m[i])
            }
            sb.append("],")
        }
        val mesh = node.mesh
        val size = mesh?.let { estimateCuboidSize(it) } ?: floatArrayOf(1f, 1f, 1f)
        sb.append("\"sz\":[").append(size[0]).append(',').append(size[1]).append(',').append(size[2]).append("],")
        val mat = node.material
        val rgba = mat?.baseColorFactor ?: floatArrayOf(1f, 1f, 1f, 1f)
        sb.append("\"bc\":[").append(rgba[0]).append(',').append(rgba[1]).append(',')
            .append(rgba[2]).append(',').append(rgba.getOrElse(3) { 1f }).append("],")
        sb.append("\"m\":").append(mat?.metallic ?: 0f).append(',')
        sb.append("\"R\":").append(mat?.roughness ?: 0.5f)
        if (node.children.isNotEmpty()) {
            sb.append(",\"C\":[")
            node.children.forEachIndexed { i, child ->
                if (i > 0) sb.append(',')
                encodeNode(sb, child)
            }
            sb.append(']')
        }
        sb.append('}')
    }

    private fun decodeNode(o: JsObj): Node? {
        val sz = o.floatArr("sz") ?: floatArrayOf(1f, 1f, 1f)
        val bc = o.floatArr("bc") ?: floatArrayOf(1f, 1f, 1f, 1f)
        val matrix = o.floatArr("M")?.takeIf { it.size >= 16 }?.let { Mat4(it.copyOf(16)) }
        val node = Node(
            name = o.str("name") ?: "",
            position = o.vec3("p") ?: Vec3.ZERO,
            rotation = o.vec3("r") ?: Vec3.ZERO,
            scale = o.vec3("s") ?: Vec3.ONE,
            localTransform = matrix,
            mesh = CuboidGeometry.create(
                width = sz.getOrElse(0) { 1f },
                height = sz.getOrElse(1) { 1f },
                depth = sz.getOrElse(2) { 1f },
            ),
            material = PhysicallyBasedMaterial(
                baseColorFactor = floatArrayOf(
                    bc.getOrElse(0) { 1f },
                    bc.getOrElse(1) { 1f },
                    bc.getOrElse(2) { 1f },
                    bc.getOrElse(3) { 1f },
                ),
                metallic = o.num("m") ?: 0f,
                roughness = o.num("R") ?: 0.5f,
            ),
        )
        o.arr("C")?.forEach { item ->
            val childObj = item as? JsObj ?: return@forEach
            decodeNode(childObj)?.let { node.addChild(it) }
        }
        return node
    }

    private fun estimateCuboidSize(mesh: Mesh): FloatArray {
        var maxX = 0f
        var maxY = 0f
        var maxZ = 0f
        val v = mesh.vertexInterleaved
        var i = 0
        while (i + 2 < v.size) {
            maxX = kotlin.math.max(maxX, kotlin.math.abs(v[i]))
            maxY = kotlin.math.max(maxY, kotlin.math.abs(v[i + 1]))
            maxZ = kotlin.math.max(maxZ, kotlin.math.abs(v[i + 2]))
            i += Mesh.FLOATS_PER_VERTEX
        }
        return floatArrayOf(maxX * 2f, maxY * 2f, maxZ * 2f)
    }

    private fun appendVec3(sb: StringBuilder, key: String, v: Vec3): StringBuilder {
        sb.append('"').append(key).append("\":[")
            .append(v.x).append(',').append(v.y).append(',').append(v.z).append(']')
        return sb
    }

    private fun jsonString(s: String): String =
        buildString {
            append('"')
            for (ch in s) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }

    private fun cameraDefaultFovy(): Float = (45f * kotlin.math.PI / 180.0).toFloat()

    // --- minimal JSON subset parser (objects/arrays/numbers/strings) ---

    private class JsObj(val map: Map<String, Any?>) {
        fun num(key: String): Float? = when (val v = map[key]) {
            is Number -> v.toFloat()
            is String -> v.toFloatOrNull()
            else -> null
        }

        fun str(key: String): String? = map[key] as? String

        fun obj(key: String): JsObj? = map[key] as? JsObj

        fun arr(key: String): List<Any?>? = map[key] as? List<*>

        fun vec3(key: String): Vec3? {
            val a = floatArr(key) ?: return null
            if (a.size < 3) return null
            return Vec3(a[0], a[1], a[2])
        }

        fun floatArr(key: String): FloatArray? {
            val list = map[key] as? List<*> ?: return null
            return FloatArray(list.size) { idx ->
                when (val v = list[idx]) {
                    is Number -> v.toFloat()
                    is String -> v.toFloatOrNull() ?: 0f
                    else -> 0f
                }
            }
        }
    }

    private fun parseObject(src: String): JsObj? {
        val p = Parser(src)
        return p.parseValue() as? JsObj
    }

    private class Parser(val s: String) {
        var i = 0

        fun parseValue(): Any? {
            skipWs()
            if (i >= s.length) return null
            return when (val c = s[i]) {
                '{' -> parseObj()
                '[' -> parseArr()
                '"' -> parseStr()
                't', 'f', 'n' -> parseLiteral()
                else -> if (c == '-' || c.isDigit()) parseNum() else null
            }
        }

        private fun parseObj(): JsObj {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek('}')) {
                i++
                return JsObj(map)
            }
            while (true) {
                skipWs()
                val key = parseStr()
                skipWs()
                expect(':')
                map[key] = parseValue()
                skipWs()
                if (peek('}')) {
                    i++
                    break
                }
                expect(',')
            }
            return JsObj(map)
        }

        private fun parseArr(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWs()
            if (peek(']')) {
                i++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWs()
                if (peek(']')) {
                    i++
                    break
                }
                expect(',')
            }
            return list
        }

        private fun parseStr(): String {
            expect('"')
            val sb = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> break
                    '\\' -> {
                        if (i >= s.length) break
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 <= s.length) {
                                    val hex = s.substring(i, i + 4)
                                    sb.append(hex.toInt(16).toChar())
                                    i += 4
                                }
                            }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseNum(): Number {
            val start = i
            if (peek('-')) i++
            while (i < s.length && s[i].isDigit()) i++
            if (peek('.')) {
                i++
                while (i < s.length && s[i].isDigit()) i++
            }
            if (peek('e') || peek('E')) {
                i++
                if (peek('+') || peek('-')) i++
                while (i < s.length && s[i].isDigit()) i++
            }
            return s.substring(start, i).toDouble()
        }

        private fun parseLiteral(): Any? {
            return when {
                s.startsWith("true", i) -> {
                    i += 4
                    true
                }
                s.startsWith("false", i) -> {
                    i += 5
                    false
                }
                s.startsWith("null", i) -> {
                    i += 4
                    null
                }
                else -> null
            }
        }

        private fun skipWs() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun peek(c: Char): Boolean = i < s.length && s[i] == c

        private fun expect(c: Char) {
            skipWs()
            if (i >= s.length || s[i] != c) error("expected $c at $i")
            i++
        }
    }
}
