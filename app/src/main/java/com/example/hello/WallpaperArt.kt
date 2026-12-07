package com.example.hello

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/** Draws the built-in wallpapers at any size. */
object WallpaperArt {

    val names = listOf("Sunset", "Aurora", "Grid", "Stars", "Rings", "Plasma")

    fun render(style: Int, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        when (style) {
            0 -> sunset(c, w, h)
            1 -> aurora(c, w, h)
            2 -> grid(c, w, h)
            3 -> stars(c, w, h)
            4 -> rings(c, w, h)
            else -> plasma(c, w, h)
        }
        return bmp
    }

    private fun paint(block: Paint.() -> Unit = {}) = Paint(Paint.ANTI_ALIAS_FLAG).apply(block)

    private fun vertical(c: Canvas, w: Int, h: Int, colors: IntArray, pos: FloatArray? = null) {
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(),
            paint { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), colors, pos, Shader.TileMode.CLAMP) })
    }

    private fun sunset(c: Canvas, w: Int, h: Int) {
        val horizon = h * 0.62f
        vertical(c, w, h, intArrayOf(Color.parseColor("#12082E"), Color.parseColor("#6A1B9A"),
            Color.parseColor("#FF2E93"), Color.parseColor("#FF9A3C")), floatArrayOf(0f, 0.35f, 0.55f, 0.62f))
        val r = w * 0.32f
        c.drawCircle(w / 2f, horizon - r * 0.55f, r, paint {
            shader = LinearGradient(0f, horizon - r * 1.5f, 0f, horizon,
                Color.parseColor("#FFE066"), Color.parseColor("#FF2E93"), Shader.TileMode.CLAMP)
        })
        // dark ground with grid
        c.drawRect(0f, horizon, w.toFloat(), h.toFloat(), paint { color = Color.parseColor("#0B0720") })
        val line = paint { color = Color.parseColor("#B388FF"); strokeWidth = w * 0.004f; alpha = 160 }
        for (k in 1..10) {
            val y = horizon + (h - horizon) * (k / 10f) * (k / 10f)
            c.drawLine(0f, y, w.toFloat(), y, line)
        }
        for (i in -8..8) c.drawLine(w / 2f, horizon, w / 2f + i * w * 0.18f, h.toFloat(), line)
        // mountains
        val m = Path().apply {
            moveTo(0f, horizon); lineTo(w * 0.15f, horizon - h * 0.07f); lineTo(w * 0.3f, horizon - h * 0.02f)
            lineTo(w * 0.45f, horizon - h * 0.09f); lineTo(w * 0.6f, horizon); close()
            moveTo(w * 0.55f, horizon); lineTo(w * 0.75f, horizon - h * 0.08f); lineTo(w * 0.9f, horizon - h * 0.03f)
            lineTo(w.toFloat(), horizon - h * 0.06f); lineTo(w.toFloat(), horizon); close()
        }
        c.drawPath(m, paint { color = Color.parseColor("#1A0B3B") })
    }

    private fun aurora(c: Canvas, w: Int, h: Int) {
        vertical(c, w, h, intArrayOf(Color.parseColor("#050816"), Color.parseColor("#0A2A3C")))
        stars(c, w, h, 90, 3)
        val colors = listOf("#00E5FF", "#7C4DFF", "#00FFA3")
        colors.forEachIndexed { i, hex ->
            val base = h * (0.30f + i * 0.13f)
            val path = Path().moveTo(0f, h.toFloat()).let { Path() }
            path.moveTo(0f, h.toFloat())
            var x = 0f
            while (x <= w) {
                val y = base + sin(x / w * 2 * PI + i * 1.3).toFloat() * h * 0.06f + sin(x / w * 5 * PI + i).toFloat() * h * 0.015f
                path.lineTo(x, y)
                x += w / 60f
            }
            path.lineTo(w.toFloat(), h.toFloat()); path.close()
            c.drawPath(path, paint {
                shader = LinearGradient(0f, base - h * 0.08f, 0f, base + h * 0.35f,
                    Color.parseColor(hex) and 0x00FFFFFF or (0xB0 shl 24), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        }
    }

    private fun grid(c: Canvas, w: Int, h: Int) {
        c.drawColor(Color.parseColor("#070B1A"))
        val horizon = h * 0.5f
        c.drawRect(0f, 0f, w.toFloat(), horizon, paint {
            shader = LinearGradient(0f, 0f, 0f, horizon, Color.parseColor("#070B1A"), Color.parseColor("#2A0F4F"), Shader.TileMode.CLAMP)
        })
        val glow = paint { color = Color.parseColor("#00E5FF"); strokeWidth = w * 0.006f; setShadowLayer(w * 0.02f, 0f, 0f, Color.parseColor("#00E5FF")) }
        for (k in 1..14) {
            val y = horizon + (h - horizon) * (k / 14f) * (k / 14f)
            c.drawLine(0f, y, w.toFloat(), y, glow)
        }
        for (i in -12..12) c.drawLine(w / 2f, horizon, w / 2f + i * w * 0.2f, h.toFloat(), glow)
        c.drawLine(0f, horizon, w.toFloat(), horizon, paint { color = Color.parseColor("#FF2E93"); strokeWidth = w * 0.01f; setShadowLayer(w * 0.03f, 0f, 0f, Color.parseColor("#FF2E93")) })
    }

    private fun stars(c: Canvas, w: Int, h: Int, count: Int = 220, seed: Int = 7, background: Boolean = true) {
        if (background) {
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint {
                shader = RadialGradient(w / 2f, h * 0.4f, h * 0.8f, Color.parseColor("#1A1038"), Color.parseColor("#04050E"), Shader.TileMode.CLAMP)
            })
            c.drawCircle(w * 0.25f, h * 0.3f, w * 0.5f, paint { shader = RadialGradient(w * 0.25f, h * 0.3f, w * 0.5f, Color.parseColor("#557C4DFF"), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
            c.drawCircle(w * 0.8f, h * 0.7f, w * 0.55f, paint { shader = RadialGradient(w * 0.8f, h * 0.7f, w * 0.55f, Color.parseColor("#4400E5FF"), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        }
        val rnd = Random(seed.toLong())
        val p = paint { color = Color.WHITE }
        repeat(count) {
            p.alpha = 80 + rnd.nextInt(176)
            c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, 0.6f + rnd.nextFloat() * w * 0.003f, p)
        }
    }

    private fun rings(c: Canvas, w: Int, h: Int) {
        c.drawColor(Color.parseColor("#080A1C"))
        val cx = w / 2f
        val cy = h * 0.5f
        for (i in 1..9) {
            val col = if (i % 2 == 0) Color.parseColor("#00E5FF") else Color.parseColor("#7C4DFF")
            c.drawCircle(cx, cy, w * 0.09f * i, paint {
                style = Paint.Style.STROKE
                strokeWidth = w * 0.008f
                color = col
                alpha = 255 - i * 22
                setShadowLayer(w * 0.025f, 0f, 0f, col)
            })
        }
        c.drawCircle(cx, cy, w * 0.05f, paint { shader = RadialGradient(cx, cy, w * 0.05f, Color.WHITE, Color.parseColor("#7C4DFF"), Shader.TileMode.CLAMP) })
    }

    private fun plasma(c: Canvas, w: Int, h: Int) {
        c.drawColor(Color.parseColor("#0A0618"))
        val blobs = listOf(
            Triple(0.2f to 0.2f, 0.7f, "#FF2E93"), Triple(0.85f to 0.35f, 0.65f, "#7C4DFF"),
            Triple(0.3f to 0.75f, 0.75f, "#00E5FF"), Triple(0.8f to 0.9f, 0.6f, "#FF9A3C")
        )
        for ((pos, rad, hex) in blobs) {
            val x = pos.first * w; val y = pos.second * h; val r = rad * w
            c.drawCircle(x, y, r, paint {
                shader = RadialGradient(x, y, r, Color.parseColor(hex) and 0x00FFFFFF or (0xCC shl 24), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        }
    }
}
