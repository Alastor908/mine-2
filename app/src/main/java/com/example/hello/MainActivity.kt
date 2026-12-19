package com.example.hello

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.CheckBox
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val violet = Color.parseColor("#7C4DFF")
    private val cyan = Color.parseColor("#00E5FF")
    private val card = Color.parseColor("#1B2038")
    private val textMain = Color.parseColor("#EAF0FF")
    private val textDim = Color.parseColor("#8A94B8")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun gradientButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(violet, cyan))
            .apply { cornerRadius = dp(16).toFloat() }
        elevation = dp(8).toFloat()
        setOnClickListener { onClick() }
    }

    private fun section(title: String, vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(card, 18, Color.parseColor("#2A3158"))
        setPadding(dp(18), dp(16), dp(18), dp(16))
        addView(TextView(this@MainActivity).apply {
            text = title
            textSize = 13f
            letterSpacing = 0.1f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
        })
        views.forEach { addView(it) }
    }.also { it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val title = TextView(this).apply {
            text = "NEON SCREEN"
            textSize = 30f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            letterSpacing = 0.12f
            setTextColor(cyan)
            setShadowLayer(24f, 0f, 0f, cyan)
        }
        val subtitle = TextView(this).apply {
            text = "Wallpapers for your screen."
            textSize = 14f
            setTextColor(textDim)
        }

        val wallpaperText = TextView(this).apply {
            text = "Tap a design, or pick your own photo. You choose home screen, lock screen, or both."
            setTextColor(textDim)
            setPadding(0, dp(8), 0, dp(12))
        }
        val wallpaperBtn = gradientButton("CHOOSE WALLPAPER") {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1)
        }

        val thumbs = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(LinearLayout(this@MainActivity).apply {
                (0 until Wallpapers.count).forEach { i ->
                    val name = Wallpapers.name(i)
                    val tw = dp(96); val th = dp(170)
                    val bmp = Wallpapers.render(this@MainActivity, i, tw, th)
                    addView(LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        addView(ImageView(this@MainActivity).apply {
                            setImageBitmap(bmp)
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat())
                            }
                            clipToOutline = true
                        }, LinearLayout.LayoutParams(tw, th))
                        addView(TextView(this@MainActivity).apply {
                            text = name; textSize = 12f; setTextColor(textDim); setPadding(0, dp(4), 0, 0)
                        })
                        setOnClickListener { applyArt(i) }
                    }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
                }
            })
        }

        val auto = Wallpapers.prefs(this)
        val intervals = listOf("15 minutes" to 15, "1 hour" to 60, "6 hours" to 360, "1 day" to 1440)
        val targets = listOf("Home screen", "Lock screen", "Both")
        fun pill(label: String, onClick: (Button) -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(textMain)
            background = rounded(Color.parseColor("#262D4D"), 12, violet)
            setOnClickListener { onClick(this) }
        }
        fun intervalText() = "Change every: " + (intervals.firstOrNull { it.second == auto.getInt("minutes", 60) }?.first ?: "1 hour")
        val autoSwitch = Switch(this).apply {
            text = "Change wallpaper automatically"
            textSize = 16f
            setTextColor(textMain)
            isChecked = auto.getBoolean("enabled", false)
            setOnCheckedChangeListener { _, on ->
                auto.edit().putBoolean("enabled", on).apply()
                Wallpapers.reschedule(this@MainActivity)
            }
        }
        val intervalBtn = pill(intervalText()) { b ->
            AlertDialog.Builder(this).setTitle("Change every")
                .setItems(intervals.map { it.first }.toTypedArray()) { _, i ->
                    auto.edit().putInt("minutes", intervals[i].second).apply()
                    b.text = intervalText()
                    Wallpapers.reschedule(this)
                }.show()
        }
        val targetBtn = pill("On: " + targets[auto.getInt("target", 2)]) { b ->
            AlertDialog.Builder(this).setTitle("Change wallpaper on")
                .setItems(targets.toTypedArray()) { _, i ->
                    auto.edit().putInt("target", i).apply()
                    b.text = "On: " + targets[i]
                }.show()
        }
        val onlyPics = CheckBox(this).apply {
            text = "Only use my 4 photos"
            setTextColor(textMain)
            buttonTintList = ColorStateList.valueOf(cyan)
            isChecked = auto.getBoolean("onlyPics", false)
            setOnCheckedChangeListener { _, on -> auto.edit().putBoolean("onlyPics", on).putInt("idx", 0).apply() }
        }
        val changeNow = pill("Change now") {
            Thread {
                val msg = try { Wallpapers.applyNext(this); "Wallpaper changed" } catch (e: Exception) { "Couldn't change: ${e.message}" }
                runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
            }.start()
        }
        fun gap(v: View) = v.also { it.layoutParams = LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(8) } }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(section("AUTO-CHANGE", autoSwitch, gap(intervalBtn), gap(targetBtn), onlyPics, gap(changeNow)))
            addView(section("WALLPAPER", wallpaperText, thumbs, wallpaperBtn.also {
                it.layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(14) }
            }))
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(dp(20), dp(20), dp(20), dp(8))
            addView(title)
            addView(subtitle, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(20) })
            addView(ScrollView(this@MainActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(content)
            }, LinearLayout.LayoutParams(-1, 0, 1f))
        })
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != 1 || resultCode != RESULT_OK || uri == null) return
        chooseTarget { flags ->
            contentResolver.openInputStream(uri)!!.use { WallpaperManager.getInstance(this).setStream(it, null, true, flags) }
        }
    }

    /** Renders a built-in design at full screen size and sets it as the wallpaper. */
    private fun applyArt(style: Int) {
        chooseTarget { flags ->
            Wallpapers.apply(this, style, flags)
        }
    }

    private fun chooseTarget(apply: (Int) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle("Set wallpaper on")
            .setItems(arrayOf("Home screen", "Lock screen", "Both")) { _, which ->
                val flags = when (which) {
                    0 -> WallpaperManager.FLAG_SYSTEM
                    1 -> WallpaperManager.FLAG_LOCK
                    else -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                Toast.makeText(this, "Setting wallpaper…", Toast.LENGTH_SHORT).show()
                Thread {
                    val msg = try { apply(flags); "Wallpaper set" } catch (e: Exception) { "Couldn't set wallpaper: ${e.message}" }
                    runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
                }.start()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
