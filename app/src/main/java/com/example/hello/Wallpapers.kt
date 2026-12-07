package com.example.hello

import android.app.WallpaperManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect

/** All wallpapers: the bundled pictures first, then the drawn designs. */
object Wallpapers {

    private val photos = listOf("pic1.jpg", "pic2.jpg", "pic3.jpg", "pic4.jpg")
    val photoCount get() = photos.size
    val count get() = photos.size + WallpaperArt.names.size

    fun name(i: Int) = if (i < photos.size) "Photo ${i + 1}" else WallpaperArt.names[i - photos.size]

    fun render(ctx: Context, i: Int, w: Int, h: Int): Bitmap =
        if (i < photos.size) photo(ctx, photos[i], w, h) else WallpaperArt.render(i - photos.size, w, h)

    /** Loads a bundled picture, scaled and cropped from the centre to fill w x h. */
    private fun photo(ctx: Context, file: String, w: Int, h: Int): Bitmap {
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

    fun apply(ctx: Context, i: Int, flags: Int) {
        val dm = ctx.resources.displayMetrics
        WallpaperManager.getInstance(ctx).setBitmap(render(ctx, i, dm.widthPixels, dm.heightPixels), null, true, flags)
    }

    // ---- auto-change ----

    private const val JOB_ID = 42

    fun prefs(ctx: Context) = ctx.getSharedPreferences("auto", Context.MODE_PRIVATE)

    fun flagsFor(target: Int) = when (target) {
        0 -> WallpaperManager.FLAG_SYSTEM
        1 -> WallpaperManager.FLAG_LOCK
        else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
    }

    /** Sets the next wallpaper in the rotation. */
    fun applyNext(ctx: Context) {
        val p = prefs(ctx)
        val pool = if (p.getBoolean("onlyPics", false)) (0 until photos.size).toList() else (0 until count).toList()
        val idx = p.getInt("idx", 0)
        apply(ctx, pool[idx % pool.size], flagsFor(p.getInt("target", 2)))
        p.edit().putInt("idx", (idx + 1) % pool.size).apply()
    }

    /** Starts or stops the repeating job to match the saved settings. */
    fun reschedule(ctx: Context) {
        val js = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
        js.cancel(JOB_ID)
        val p = prefs(ctx)
        if (!p.getBoolean("enabled", false)) return
        val minutes = p.getInt("minutes", 60).coerceAtLeast(15)
        js.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(ctx, WallpaperJobService::class.java))
                .setPeriodic(minutes * 60_000L)
                .setPersisted(true)
                .build()
        )
    }
}

/** Runs in the background to change the wallpaper on schedule. */
class WallpaperJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread {
            try { Wallpapers.applyNext(applicationContext) } catch (_: Exception) { }
            jobFinished(params, false)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters) = false
}
