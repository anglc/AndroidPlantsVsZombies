package com.anglc.plantsvszombies

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

class AssetStore(private val assets: AssetManager) {
    val graphics = mutableMapOf<String, List<Bitmap>>()
    var plantRect: JSONObject = JSONObject()
    var zombieRect: JSONObject = JSONObject()

    fun loadAll() {
        loadGfx("graphics")
        plantRect = JSONObject(readText("data/entity/plant.json"))
            .getJSONObject("plant_image_rect")
        zombieRect = JSONObject(readText("data/entity/zombie.json"))
            .getJSONObject("zombie_image_rect")
    }

    fun readText(path: String): String {
        assets.open(path).use { input ->
            return BufferedReader(InputStreamReader(input)).readText()
        }
    }

    fun levelJson(levelNum: Int): JSONObject =
        JSONObject(readText("data/map/level_$levelNum.json"))

    fun frames(name: String): List<Bitmap> =
        graphics[name] ?: emptyList()

    fun first(name: String): Bitmap? = frames(name).firstOrNull()

    fun crop(
        src: Bitmap,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        scale: Float = 1f,
        colorKey: Int? = Color.BLACK
    ): Bitmap {
        val safeW = w.coerceAtMost(src.width - x).coerceAtLeast(1)
        val safeH = h.coerceAtMost(src.height - y).coerceAtLeast(1)
        val piece = Bitmap.createBitmap(src, x.coerceAtLeast(0), y.coerceAtLeast(0), safeW, safeH)
        val keyed = if (colorKey != null) applyColorKey(piece, colorKey) else piece
        if (scale == 1f) return keyed
        val nw = (keyed.width * scale).toInt().coerceAtLeast(1)
        val nh = (keyed.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(keyed, nw, nh, true)
    }

    private fun applyColorKey(src: Bitmap, key: Int): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(out.width * out.height)
        out.getPixels(pixels, 0, out.width, 0, 0, out.width, out.height)
        val kr = Color.red(key)
        val kg = Color.green(key)
        val kb = Color.blue(key)
        for (i in pixels.indices) {
            val c = pixels[i]
            if (Color.red(c) == kr && Color.green(c) == kg && Color.blue(c) == kb) {
                pixels[i] = Color.TRANSPARENT
            }
        }
        out.setPixels(pixels, 0, out.width, 0, 0, out.width, out.height)
        return out
    }

    private fun loadGfx(root: String) {
        val top = assets.list(root) ?: return
        for (name1 in top) {
            val dir1 = "$root/$name1"
            val level2 = assets.list(dir1) ?: continue
            // Detect if dir1 contains only files (Screen) or subdirs (Plants/Zombies)
            val sample = level2.firstOrNull() ?: continue
            val samplePath = "$dir1/$sample"
            val sampleKids = assets.list(samplePath)
            if (sampleKids == null || sampleKids.isEmpty()) {
                // files directly under dir1
                for (file in level2) {
                    if (!isImage(file)) continue
                    val name = file.substringBeforeLast('.')
                    val bmp = decode("$dir1/$file") ?: continue
                    graphics[name] = listOf(bmp)
                }
            } else {
                for (name2 in level2) {
                    val dir2 = "$dir1/$name2"
                    val level3 = assets.list(dir2) ?: continue
                    val first3 = level3.firstOrNull() ?: continue
                    val path3 = "$dir2/$first3"
                    val kids3 = assets.list(path3)
                    if (kids3 != null && kids3.isNotEmpty()) {
                        for (name3 in level3) {
                            val dir3 = "$dir2/$name3"
                            val imageName = name3.substringBeforeLast('.')
                            graphics[imageName] = loadFrames(dir3, imageName)
                        }
                    } else {
                        val imageName = name2.substringBeforeLast('.')
                        if (!graphics.containsKey(imageName)) {
                            graphics[imageName] = loadFrames(dir2, imageName)
                        }
                    }
                }
            }
        }
    }

    private fun loadFrames(directory: String, imageName: String): List<Bitmap> {
        val files = assets.list(directory) ?: return emptyList()
        val tmp = sortedMapOf<Int, Bitmap>()
        val indexStart = imageName.length + 1
        for (pic in files) {
            if (!isImage(pic)) continue
            val name = pic.substringBeforeLast('.')
            val index = name.substring(indexStart).toIntOrNull() ?: continue
            val bmp = decode("$directory/$pic") ?: continue
            tmp[index] = bmp
        }
        return tmp.values.toList()
    }

    private fun decode(path: String): Bitmap? = try {
        assets.open(path).use { BitmapFactory.decodeStream(it) }
    } catch (_: Exception) {
        null
    }

    private fun isImage(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".png") || lower.endsWith(".jpg") ||
            lower.endsWith(".bmp") || lower.endsWith(".gif")
    }

    companion object {
        fun drawBitmap(canvas: Canvas, bmp: Bitmap, x: Float, y: Float, paint: Paint? = null) {
            canvas.drawBitmap(bmp, x, y, paint)
        }

        fun drawBitmapRect(
            canvas: Canvas,
            bmp: Bitmap,
            dx: Int,
            dy: Int,
            alpha: Int = 255,
            paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        ) {
            paint.alpha = alpha
            canvas.drawBitmap(bmp, dx.toFloat(), dy.toFloat(), paint)
        }
    }
}

data class FrameRect(val x: Int, val y: Int, val width: Int, val height: Int)

fun JSONObject.frameRectOrNull(name: String): FrameRect? {
    if (!has(name)) return null
    val o = getJSONObject(name)
    val x = o.optInt("x", 0)
    val y = o.optInt("y", 0)
    val width = o.optInt("width", 0)
    val height = o.optInt("height", 0)
    if (width <= 0 || height <= 0) return null
    return FrameRect(x, y, width, height)
}
