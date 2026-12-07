package com.example.hello

import android.animation.ObjectAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray

class MainActivity : Activity() {

    private val violet = Color.parseColor("#7C4DFF")
    private val cyan = Color.parseColor("#00E5FF")
    private val card = Color.parseColor("#1B2038")
    private val textMain = Color.parseColor("#EAF0FF")
    private val textDim = Color.parseColor("#8A94B8")

    private val notes = mutableListOf<String>()
    private lateinit var listBox: LinearLayout
    private lateinit var empty: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        load()

        val title = TextView(this).apply {
            text = "NEON NOTES"
            textSize = 30f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            letterSpacing = 0.12f
            setTextColor(cyan)
            setShadowLayer(24f, 0f, 0f, cyan)
        }
        val subtitle = TextView(this).apply {
            text = "Capture ideas. Glow up your day."
            textSize = 14f
            setTextColor(textDim)
        }

        val input = EditText(this).apply {
            hint = "Write a note…"
            setHintTextColor(textDim)
            setTextColor(textMain)
            textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = rounded(card, 16, violet)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val add = Button(this).apply {
            text = "ADD"
            isAllCaps = true
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(violet, cyan)).apply {
                cornerRadius = dp(16).toFloat()
            }
            elevation = dp(8).toFloat()
        }
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(input, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(add, LinearLayout.LayoutParams(dp(84), dp(52)).apply { marginStart = dp(10) })
        }

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        empty = TextView(this).apply {
            text = "Nothing here yet.\nAdd your first note above."
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(textDim)
            setPadding(0, dp(48), 0, 0)
        }

        add.setOnClickListener {
            val t = input.text.toString().trim()
            if (t.isNotEmpty()) {
                notes.add(0, t)
                input.text.clear()
                save()
                render(animateFirst = true)
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(dp(20), dp(20), dp(20), dp(8))
            addView(title)
            addView(subtitle, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(20) })
            addView(inputRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
            addView(ScrollView(this@MainActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(listBox)
                    addView(empty, LinearLayout.LayoutParams(-1, -2))
                })
            }, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(root)
        render(false)
    }

    private fun render(animateFirst: Boolean) {
        listBox.removeAllViews()
        empty.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
        notes.forEachIndexed { i, text ->
            val tv = TextView(this).apply {
                this.text = text
                textSize = 16f
                setTextColor(textMain)
                background = rounded(card, 18, Color.parseColor("#2A3158"))
                setPadding(dp(18), dp(16), dp(18), dp(16))
                setOnClickListener { confirmDelete(i) }
            }
            listBox.addView(tv, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            if (animateFirst && i == 0) {
                tv.alpha = 0f
                ObjectAnimator.ofFloat(tv, View.ALPHA, 0f, 1f).setDuration(350).start()
                ObjectAnimator.ofFloat(tv, View.TRANSLATION_Y, -dp(16).toFloat(), 0f).setDuration(350).start()
            }
        }
    }

    private fun confirmDelete(index: Int) {
        AlertDialog.Builder(this)
            .setMessage("Delete this note?")
            .setPositiveButton("Delete") { _, _ -> notes.removeAt(index); save(); render(false) }
            .setNegativeButton("Keep", null)
            .show()
    }

    private fun save() {
        getSharedPreferences("notes", Context.MODE_PRIVATE).edit()
            .putString("items", JSONArray(notes).toString()).apply()
    }

    private fun load() {
        val raw = getSharedPreferences("notes", Context.MODE_PRIVATE).getString("items", "[]") ?: "[]"
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) notes.add(arr.getString(i))
    }
}
