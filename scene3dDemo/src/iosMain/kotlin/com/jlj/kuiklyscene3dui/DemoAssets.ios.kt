@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.jlj.kuiklyscene3dui

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

actual object DemoAssets {
    actual suspend fun readBytes(path: String): ByteArray {
        val cleaned = path.removePrefix("/")
        val slash = cleaned.lastIndexOf('/')
        val (dir, nameWithExt) = if (slash >= 0) {
            cleaned.substring(0, slash) to cleaned.substring(slash + 1)
        } else {
            null to cleaned
        }
        val dot = nameWithExt.lastIndexOf('.')
        val (name, ext) = if (dot > 0) {
            nameWithExt.substring(0, dot) to nameWithExt.substring(dot + 1)
        } else {
            nameWithExt to null
        }
        val filePath = NSBundle.mainBundle.pathForResource(name, ext, dir)
            ?: throw IllegalStateException("DemoAssets: NSBundle pathForResource failed: $cleaned")
        val data = NSData.create(filePath)
            ?: throw IllegalStateException("DemoAssets: NSData read failed: $filePath")
        val len = data.length.toInt()
        if (len <= 0) return ByteArray(0)
        val out = ByteArray(len)
        out.usePinned { pinned ->
            memcpy(pinned.addressOf(0), data.bytes, data.length)
        }
        return out
    }
}
