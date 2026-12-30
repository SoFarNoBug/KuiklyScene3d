package com.jlj.kuiklyscene3dui

import kotlinx.browser.window
import kotlinx.coroutines.await
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Uint8Array
import org.w3c.fetch.Response

actual object DemoAssets {
    actual suspend fun readBytes(path: String): ByteArray {
        val cleaned = path.removePrefix("/")
        val url = if (cleaned.startsWith("assets/")) cleaned else "assets/$cleaned"
        val response = window.fetch(url).await().unsafeCast<Response>()
        if (!response.ok) {
            throw IllegalStateException("DemoAssets: fetch HTTP ${response.status}: $url")
        }
        val ab = response.arrayBuffer().await().unsafeCast<ArrayBuffer>()
        return arrayBufferToByteArray(ab)
    }

    private fun arrayBufferToByteArray(ab: ArrayBuffer): ByteArray {
        val u8 = Uint8Array(ab)
        val len = u8.length
        val out = ByteArray(len)
        val dyn = u8.asDynamic()
        for (i in 0 until len) {
            out[i] = (dyn[i] as Number).toByte()
        }
        return out
    }
}
