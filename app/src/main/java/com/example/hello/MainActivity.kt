package com.example.hello

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Shows one of the 4 bundled photos as the app's own background; the button cycles to the next. */
class MainActivity : Activity() {

    private val violet = Color.parseColor("#7C4DFF")
    private val cyan = Color.parseColor("#00E5FF")
    private val card = Color.parseColor("#1B2038")
    private val textMain = Color.parseColor("#EAF0FF")
    private val textDim = Color.parseColor("#8A94B8")

    private lateinit var bgImage: ImageView
    private lateinit var counterLabel: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveMode()

        val title = TextView(this).apply {
            text = "NEON SCREEN"
            textSize = 30f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            letterSpacing = 0.12f
            setTextColor(cyan)
            setShadowLayer(24f, 0f, 0f, cyan)
        }
        val subtitle = TextView(this).apply {
            text = "Your photos, as the background."
            textSize = 14f
            setTextColor(textDim)
        }

        counterLabel = TextView(this).apply {
            textSize = 13f
            setTextColor(textDim)
            setPadding(0, dp(8), 0, dp(12))
        }
        val changeBtn = Button(this).apply {
            text = "CHANGE WALLPAPER"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(violet, cyan))
                .apply { cornerRadius = dp(16).toFloat() }
            elevation = dp(8).toFloat()
            setOnClickListener { showBackground(Wallpapers.nextIndex(this@MainActivity)) }
        }

        val libraryBtn = Button(this).apply {
            text = "OPEN APP LIBRARY"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(violet, cyan))
                .apply { cornerRadius = dp(16).toFloat() }
            elevation = dp(8).toFloat()
            setOnClickListener { startActivity(Intent(this@MainActivity, LibraryActivity::class.java)) }
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(card, 18, Color.parseColor("#2A3158"))
            setPadding(dp(18), dp(16), dp(18), dp(16))
            addView(TextView(this@MainActivity).apply {
                text = "BACKGROUND"
                textSize = 13f
                letterSpacing = 0.1f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(cyan)
            })
            addView(counterLabel)
            addView(changeBtn, LinearLayout.LayoutParams(-1, dp(52)))
        }

        bgImage = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val scrim = android.view.View(this).apply {
            setBackgroundColor(Color.parseColor("#9A0B0F1E"))
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(dp(20), dp(20), dp(20), dp(20))
            addView(title)
            addView(subtitle, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(24) })
            addView(libraryBtn, LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(16) })
            addView(panel, LinearLayout.LayoutParams(-1, -2))
        }

        setContentView(FrameLayout(this).apply {
            addView(bgImage, FrameLayout.LayoutParams(-1, -1))
            addView(scrim, FrameLayout.LayoutParams(-1, -1))
            addView(content, FrameLayout.LayoutParams(-1, -1))
        })

        showBackground(Wallpapers.currentIndex(this))
    }

    override fun onResume() {
        super.onResume()
        showBackground(Wallpapers.currentIndex(this))
    }

    private fun showBackground(index: Int) {
        val dm = resources.displayMetrics
        bgImage.setImageBitmap(Wallpapers.render(this, index, dm.widthPixels, dm.heightPixels))
        counterLabel.text = "Photo ${index + 1} of ${Wallpapers.count}"
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enableImmersiveMode()
    }
}
