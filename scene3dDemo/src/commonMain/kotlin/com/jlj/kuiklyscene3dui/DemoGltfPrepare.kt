package com.jlj.kuiklyscene3dui

/** H5：JPEG 需 createImageBitmap 预解码；其它端 no-op。 */
expect suspend fun prepareGltfImageDecoders(glbBytes: ByteArray)

expect fun clearGltfImageDecoderOverride()
