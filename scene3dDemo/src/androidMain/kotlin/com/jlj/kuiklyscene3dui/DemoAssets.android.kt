package com.jlj.kuiklyscene3dui

import android.content.Context
import java.io.IOException

object DemoAndroidAssets {
    @Volatile
    var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}

actual object DemoAssets {
    actual suspend fun readBytes(path: String): ByteArray {
        val cleaned = path.removePrefix("/")
        val ctx = DemoAndroidAssets.appContext
            ?: throw IllegalStateException("DemoAssets: Android Context not set for $cleaned")
        return try {
            ctx.assets.open(cleaned).use { it.readBytes() }
        } catch (e: IOException) {
            throw IllegalStateException("DemoAssets: assets.open failed: $cleaned", e)
        }
    }
}
