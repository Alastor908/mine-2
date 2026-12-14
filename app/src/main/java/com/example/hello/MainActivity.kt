package com.example.hello

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.Bitmap
import android.graphics.Outline
import android.net.Uri
import android.view.ViewOutlineProvider
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import androidx.core.content.FileProvider
import java.io.File
import android.view.View
import android.content.res.ColorStateList
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.CheckBox
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val violet = Color.parseColor("#7C4DFF")
    private val cyan = Color.parseColor("#00E5FF")
    private val card = Color.parseColor("#1B2038")
    private val textMain = Color.parseColor("#EAF0FF")
    private val textDim = Color.parseColor("#8A94B8")

    private lateinit var banner: LinearLayout
    private lateinit var brightnessLabel: TextView
    private lateinit var rpcsxButton: Button
    private lateinit var brightnessBar: SeekBar
    private lateinit var timeoutLabel: TextView
    private var updating = false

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
            text = "Tune your display."
            textSize = 14f
            setTextColor(textDim)
        }

        banner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.parseColor("#3A2A10"), 18, Color.parseColor("#FFB300"))
            setPadding(dp(18), dp(14), dp(18), dp(14))
            addView(TextView(this@MainActivity).apply {
                text = "Allow \"Modify system settings\" so this app can change brightness, timeout and rotation."
                setTextColor(textMain)
            })
            addView(gradientButton("GRANT ACCESS") {
                startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName")))
            }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) })
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        }

        brightnessLabel = TextView(this).apply { setTextColor(textMain); textSize = 16f; setPadding(0, dp(8), 0, 0) }
        brightnessBar = SeekBar(this).apply {
            max = 255
            progressTintList = ColorStateList.valueOf(cyan)
            thumbTintList = ColorStateList.valueOf(cyan)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    val v = p.coerceAtLeast(5)
                    brightnessLabel.text = "Brightness: ${v * 100 / 255}%"
                    if (fromUser && !updating) withWrite {
                        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, v)
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }

        timeoutLabel = TextView(this).apply { setTextColor(textMain); textSize = 16f; setPadding(0, dp(8), 0, dp(8)) }
        val presets = listOf("15s" to 15_000, "30s" to 30_000, "1m" to 60_000, "2m" to 120_000, "5m" to 300_000, "10m" to 600_000)
        val timeoutRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            presets.forEach { (label, ms) ->
                addView(Button(this@MainActivity).apply {
                    text = label
                    isAllCaps = false
                    textSize = 13f
                    setTextColor(textMain)
                    background = rounded(Color.parseColor("#262D4D"), 12, violet)
                    minWidth = 0; minimumWidth = 0
                    setPadding(0, 0, 0, 0)
                    setOnClickListener { withWrite {
                        Settings.System.putInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, ms)
                        refresh()
                    } }
                }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(4) })
            }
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
            addView(banner)
            addView(gradientButton("OPEN PS REMOTE PLAY") { openRemotePlay() },
                LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(14) })
            addView(gradientButton(rpcsxLabel()) { openOrInstallRpcsx() }.also { rpcsxButton = it },
                LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(14) })
            addView(section("BRIGHTNESS", brightnessLabel, brightnessBar))
            addView(section("SCREEN TIMEOUT", timeoutLabel, timeoutRow))
            addView(section("AUTO-CHANGE", autoSwitch, gap(intervalBtn), gap(targetBtn), onlyPics, gap(changeNow)))
            addView(section("MUSIC WIDGET", TextView(this@MainActivity).apply {
                text = "Long-press your home screen, tap Widgets, and add \"Neon Screen\" to control the music playing in the background."
                setTextColor(textDim)
                setPadding(0, dp(8), 0, 0)
            }))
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

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** Reads the current system values into the controls. */
    private fun refresh() {
        updating = true
        rpcsxButton.text = rpcsxLabel()
        banner.visibility = if (Settings.System.canWrite(this)) View.GONE else View.VISIBLE
        val b = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        brightnessBar.progress = b
        brightnessLabel.text = "Brightness: ${b * 100 / 255}%"
        val t = Settings.System.getInt(contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000)
        timeoutLabel.text = "Turns off after " + if (t < 60_000) "${t / 1000} seconds" else "${t / 60_000} minute(s)"
        updating = false
    }

    /** Opens PlayStation Remote Play, or its Play Store page if it isn't installed. */
    private fun isRpcsxInstalled() =
        try { packageManager.getPackageInfo("net.rpcsx", 0); true } catch (e: Exception) { false }

    private fun rpcsxLabel() = if (isRpcsxInstalled()) "OPEN RPCSX" else "INSTALL RPCSX"

    /** Opens RPCSX if it's installed; otherwise installs the copy bundled in this app. */
    private fun openOrInstallRpcsx() {
        if (isRpcsxInstalled()) {
            val launch = packageManager.getLaunchIntentForPackage("net.rpcsx")
            if (launch != null) { startActivity(launch); return }
        }
        try {
            val dir = File(cacheDir, "installers").apply { mkdirs() }
            val out = File(dir, "rpcsx.apk")
            assets.open("bundled/rpcsx.apk").use { input -> out.outputStream().use { input.copyTo(it) } }
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", out)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't start the install: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun openRemotePlay() {
        val pkg = "com.playstation.remoteplay"
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        try {
            if (launch != null) startActivity(launch)
            else {
                Toast.makeText(this, "PS Remote Play isn't installed - opening the Play Store", Toast.LENGTH_LONG).show()
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))) }
                catch (e: Exception) { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))) }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't open it: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun withWrite(block: () -> Unit): Unit? {
        if (!Settings.System.canWrite(this)) {
            Toast.makeText(this, "Grant access first", Toast.LENGTH_SHORT).show()
            refresh()
            return null
        }
        return try { block() } catch (e: Exception) {
            Toast.makeText(this, "Couldn't change that: ${e.message}", Toast.LENGTH_LONG).show(); null
        }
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
