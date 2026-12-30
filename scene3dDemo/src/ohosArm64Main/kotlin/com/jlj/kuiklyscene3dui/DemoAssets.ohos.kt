@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.jlj.kuiklyscene3dui

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.posix.SEEK_END
import platform.posix.SEEK_SET
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.fseek
import platform.posix.ftell

/**
 * Ohos：从 Ability resourceDir（resfile）读字节。
 * 需宿主调用 [DemoOhosAssets.init]（经 NAPI `scene3d_demo_set_resfile_dir`）。
 */
object DemoOhosAssets {
    private var resfileDir: String = ""

    fun init(resfileDir: String) {
        this.resfileDir = resfileDir.trimEnd('/')
    }

    fun dirOrEmpty(): String = resfileDir
}

actual object DemoAssets {
    actual suspend fun readBytes(path: String): ByteArray {
        val cleaned = path.removePrefix("/")
        val root = DemoOhosAssets.dirOrEmpty()
        if (root.isEmpty()) {
            throw IllegalStateException("DemoAssets: Ohos resfileDir not set (call scene3d_demo_set_resfile_dir)")
        }
        val candidates = listOf(
            "$root/$cleaned",
            "$root/rawfile/$cleaned",
            "$root/resfile/$cleaned",
        )
        for (candidate in candidates) {
            readFile(candidate)?.let { return it }
        }
        throw IllegalStateException("DemoAssets: fopen failed for $cleaned under $root")
    }

    private fun readFile(path: String): ByteArray? {
        val file = fopen(path, "rb") ?: return null
        try {
            if (fseek(file, 0, SEEK_END) != 0) return null
            val lenLong = ftell(file)
            if (lenLong < 0) return null
            if (fseek(file, 0, SEEK_SET) != 0) return null
            val len = lenLong.toInt()
            if (len <= 0) return ByteArray(0)
            val out = ByteArray(len)
            out.usePinned { pinned ->
                val n = fread(pinned.addressOf(0), 1u, len.toULong(), file)
                if (n.toInt() != len) return null
            }
            return out
        } finally {
            fclose(file)
        }
    }
}
