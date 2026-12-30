package com.jlj.kuiklyscene3d

import com.jlj.kmp.gltf.GltfImage
import com.jlj.kmp.gltf.GltfImageDecoder
import com.jlj.kmp.gltf.GltfImageDecoders
import org.khronos.webgl.Uint8Array
import kotlin.js.Promise

/**
 * H5：IrGltfLoader / GltfDocument 走 sync 解码；平台默认无 JPEG。
 * 先 createImageBitmap 预解全部嵌入图，再 [GltfImageDecoders.setDefault] 命中缓存。
 */
object Scene3dH5GltfImages {
    private class ByteKey(val bytes: ByteArray) {
        override fun equals(other: Any?): Boolean =
            other is ByteKey && bytes.contentEquals(other.bytes)

        override fun hashCode(): Int = bytes.contentHashCode()
    }

    fun withPreloadedDecoders(glb: ByteArray): Promise<Unit> {
        return preload(glb).then { cache ->
            val decoder = GltfImageDecoder { _, bytes ->
                cache[ByteKey(bytes)]
                    ?: throw IllegalStateException("H5 glTF image cache miss (size=${bytes.size})")
            }
            GltfImageDecoders.setDefault(decoder)
        }
    }

    fun clearOverride() {
        GltfImageDecoders.setDefault(null)
    }

    private fun preload(glb: ByteArray): Promise<Map<ByteKey, GltfImage>> {
        val slices = extractEmbeddedImageSlices(glb)
        if (slices.isEmpty()) {
            return Promise.resolve(emptyMap())
        }
        val jobs = slices.map { (mime, bytes) ->
            decodeBrowserImage(mime, bytes).then { img -> ByteKey(bytes) to img }
        }
        return promiseAll(jobs).then { pairs ->
            pairs.toMap()
        }
    }

    private fun extractEmbeddedImageSlices(glb: ByteArray): List<Pair<String, ByteArray>> {
        if (glb.size < 12) return emptyList()
        fun u32(o: Int): Int =
            (glb[o].toInt() and 0xff) or
                ((glb[o + 1].toInt() and 0xff) shl 8) or
                ((glb[o + 2].toInt() and 0xff) shl 16) or
                ((glb[o + 3].toInt() and 0xff) shl 24)

        val magic = u32(0)
        if (magic != 0x46546C67) return emptyList()
        val length = u32(8).coerceAtMost(glb.size)
        var off = 12
        var jsonText: String? = null
        var bin: ByteArray? = null
        while (off + 8 <= length) {
            val chunkLen = u32(off)
            val chunkType = u32(off + 4)
            off += 8
            if (off + chunkLen > length) break
            when (chunkType) {
                0x4E4F534A -> jsonText = glb.decodeToString(off, off + chunkLen).trimEnd('\u0000')
                0x004E4942 -> bin = glb.copyOfRange(off, off + chunkLen)
            }
            off += chunkLen
        }
        val json = jsonText ?: return emptyList()
        val binBytes = bin ?: return emptyList()
        val root = JSON.parse<dynamic>(json)
        val images = root.images ?: return emptyList()
        val views = root.bufferViews ?: return emptyList()
        val out = ArrayList<Pair<String, ByteArray>>()
        val n = images.length as Int
        for (i in 0 until n) {
            val image = images[i] ?: continue
            val mime = (image.mimeType as? String)?.ifBlank { null } ?: continue
            val viewIndex = (image.bufferView as? Number)?.toInt() ?: continue
            val view = views[viewIndex] ?: continue
            val byteOffset = (view.byteOffset as? Number)?.toInt() ?: 0
            val byteLength = (view.byteLength as? Number)?.toInt() ?: 0
            if (byteOffset < 0 || byteLength <= 0 || byteOffset + byteLength > binBytes.size) continue
            out += mime to binBytes.copyOfRange(byteOffset, byteOffset + byteLength)
        }
        return out
    }

    private fun decodeBrowserImage(mime: String, bytes: ByteArray): Promise<GltfImage> {
        val u8 = byteArrayToUint8Array(bytes)
        return Promise { resolve, reject ->
            js(
                """
                (function(mime, u8, ok, fail) {
                  if (typeof createImageBitmap !== 'function') {
                    fail(new Error('createImageBitmap unavailable'));
                    return;
                  }
                  var blob = new Blob([u8], { type: mime || 'application/octet-stream' });
                  createImageBitmap(blob).then(function(bmp) {
                    try {
                      // 大图（Tokyo atlas 4096）全尺寸 ImageData≈64MB，经 Kotlin/wasm 上传易变黑；
                      // 解码时直接缩到 ≤2048，与 Renderer.MAX_TEXTURE_DIM 对齐。
                      var maxDim = 2048;
                      var scale = Math.min(1, maxDim / Math.max(bmp.width, bmp.height));
                      var dw = Math.max(1, Math.floor(bmp.width * scale));
                      var dh = Math.max(1, Math.floor(bmp.height * scale));
                      var c = document.createElement('canvas');
                      c.width = dw;
                      c.height = dh;
                      var ctx = c.getContext('2d', { willReadFrequently: true });
                      if (!ctx) { fail(new Error('2d context unavailable')); return; }
                      ctx.drawImage(bmp, 0, 0, dw, dh);
                      var img = ctx.getImageData(0, 0, dw, dh);
                      var rgba = new Uint8Array(img.data.buffer.slice(0));
                      // 抽检亮度，便于 smoke / 控制台确认非全黑
                      var sum = 0, step = Math.max(1, (rgba.length / 4 / 4096) | 0) * 4;
                      for (var i = 0; i + 2 < rgba.length; i += step) {
                        sum += (rgba[i] * 3 + rgba[i+1] * 6 + rgba[i+2]) / 10;
                      }
                      var samples = Math.max(1, (rgba.length / step) | 0);
                      var mean = sum / samples;
                      if (typeof window !== 'undefined') {
                        window.__scene3dTexDiag = window.__scene3dTexDiag || [];
                        window.__scene3dTexDiag.push({
                          w: dw, h: dh, srcW: bmp.width, srcH: bmp.height,
                          mean: Math.round(mean), bytes: rgba.length
                        });
                      }
                      if (bmp.close) try { bmp.close(); } catch (e0) {}
                      ok({ w: dw, h: dh, rgba: rgba, mean: mean });
                    } catch (e) { fail(e); }
                  }).catch(fail);
                })
                """,
            ).unsafeCast<(String, Uint8Array, (dynamic) -> Unit, (dynamic) -> Unit) -> Unit>()(
                mime,
                u8,
                { raw ->
                    try {
                        val w = (raw.w as Number).toInt()
                        val h = (raw.h as Number).toInt()
                        val rgbaU8 = raw.rgba.unsafeCast<Uint8Array>()
                        val rgba = uint8ToByteArray(rgbaU8)
                        val jsMean = (raw.mean as? Number)?.toDouble() ?: -1.0
                        val copiedMean = sampleMeanLuma(rgba)
                        if (w <= 0 || h <= 0 || rgba.size < w * h * 4) {
                            reject(IllegalStateException("createImageBitmap bad size"))
                        } else if (jsMean > 20.0 && copiedMean < 1.0) {
                            reject(
                                IllegalStateException(
                                    "H5 image copy lost pixels (jsMean=${jsMean.toInt()} copied=${copiedMean.toInt()} w=$w h=$h)",
                                ),
                            )
                        } else {
                            resolve(GltfImage(width = w, height = h, rgba = rgba))
                        }
                    } catch (t: Throwable) {
                        reject(t)
                    }
                },
                { err -> reject(Throwable(err.toString())) },
            )
        }
    }

    /** ByteArray → Uint8Array：优先共享 buffer 视图，避免大图逐字节。 */
    private fun byteArrayToUint8Array(bytes: ByteArray): Uint8Array {
        return js(
            """
            (function(data) {
              if (data && data.buffer && typeof data.byteOffset === 'number') {
                return new Uint8Array(data.buffer, data.byteOffset, data.length);
              }
              var u8 = new Uint8Array(data.length);
              for (var i = 0; i < data.length; i++) u8[i] = data[i] & 0xff;
              return u8;
            })
            """,
        ).unsafeCast<(ByteArray) -> Uint8Array>()(bytes)
    }

    /**
     * Uint8Array → ByteArray。大图禁止逐字节 Kotlin 循环（易慢/错）；
     * Kotlin/JS ByteArray 底层即 Int8Array，用 set 整段拷贝。
     */
    private fun uint8ToByteArray(src: Uint8Array): ByteArray {
        val n = src.length
        val out = ByteArray(n)
        js(
            """
            (function(dst, src, n) {
              if (dst.length !== n || src.length !== n) throw new Error('uint8ToByteArray length');
              // Kotlin/JS ByteArray 为 Int8Array；直接 set 视同拷贝
              if (typeof dst.set === 'function') {
                dst.set(new Int8Array(src.buffer, src.byteOffset, n));
              } else {
                for (var i = 0; i < n; i++) dst[i] = src[i];
              }
            })
            """,
        ).unsafeCast<(ByteArray, Uint8Array, Int) -> Unit>()(out, src, n)
        return out
    }

    private fun sampleMeanLuma(rgba: ByteArray): Double {
        if (rgba.size < 4) return 0.0
        var sum = 0.0
        var n = 0
        val step = (rgba.size / 4 / 4096).coerceAtLeast(1) * 4
        var i = 0
        while (i + 2 < rgba.size) {
            val r = rgba[i].toInt() and 0xff
            val g = rgba[i + 1].toInt() and 0xff
            val b = rgba[i + 2].toInt() and 0xff
            sum += (r * 3 + g * 6 + b) / 10.0
            n++
            i += step
        }
        return if (n > 0) sum / n else 0.0
    }

    private fun <T> promiseAll(jobs: List<Promise<T>>): Promise<List<T>> {
        if (jobs.isEmpty()) return Promise.resolve(emptyList())
        return Promise { resolve, reject ->
            val arr = js("[]").unsafeCast<dynamic>()
            for (p in jobs) {
                arr.push(p)
            }
            val promiseCtor = js("Promise").unsafeCast<dynamic>()
            promiseCtor.all(arr).then(
                { results ->
                    val list = ArrayList<T>()
                    val n = (results.length as Number).toInt()
                    for (i in 0 until n) {
                        @Suppress("UNCHECKED_CAST")
                        list += results[i] as T
                    }
                    resolve(list)
                },
                { err -> reject(Throwable(err.toString())) },
            )
        }
    }
}
