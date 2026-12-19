package com.example.hello

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect

/** Loads the 4 bundled photos and remembers which one is the app's current background. */
object Wallpapers {

    private val photos = listOf("pic1.jpg", "pic2.jpg", "pic3.jpg", "pic4.jpg")
    val count get() = photos.size

    fun prefs(ctx: Context) = ctx.getSharedPreferences("background", Context.MODE_PRIVATE)

    fun currentIndex(ctx: Context) = prefs(ctx).getInt("idx", 0).mod(photos.size)

    fun nextIndex(ctx: Context): Int {
        val next = (currentIndex(ctx) + 1) % photos.size
        prefs(ctx).edit().putInt("idx", next).apply()
        return next
    }

    /** Loads a bundled picture, scaled and cropped from the centre to fill w x h. */
    fun render(ctx: Context, i: Int, w: Int, h: Int): Bitmap {
        val file = photos[i.mod(photos.size)]
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.assets.open("wallpapers/$file").use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        val src = ctx.assets.open("wallpapers/$file").use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }!!
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val target = w.toFloat() / h
        val have = src.width.toFloat() / src.height
        val crop = if (have > target) {
            val cw = (src.height * target).toInt(); Rect((src.width - cw) / 2, 0, (src.width + cw) / 2, src.height)
        } else {
            val ch = (src.width / target).toInt(); Rect(0, (src.height - ch) / 2, src.width, (src.height + ch) / 2)
        }
        Canvas(out).drawBitmap(src, crop, Rect(0, 0, w, h), null)
        return out
    }
}
