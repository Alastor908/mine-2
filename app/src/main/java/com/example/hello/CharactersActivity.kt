package com.example.hello

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.UUID

/** Home screen: pick a character to chat with, or create your own. */
class CharactersActivity : Activity() {

    private lateinit var list: LinearLayout
    private fun dp(v: Int) = Neon.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        fun small(label: String, click: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTextColor(Neon.textMain)
            background = Neon.rounded(this@CharactersActivity, Color.parseColor("#262D4D"), 12, Neon.violet)
            minWidth = 0; minimumWidth = 0
            setOnClickListener { click() }
        }
        val title = TextView(this).apply {
            text = "CHARACTERS"
            textSize = 26f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            letterSpacing = 0.12f
            setTextColor(Neon.cyan)
            setShadowLayer(20f, 0f, 0f, Neon.cyan)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(small("Settings") { Neon.showSettings(this@CharactersActivity) },
                LinearLayout.LayoutParams(-2, dp(40)).apply { marginEnd = dp(8) })
            addView(small("+ New") { editCharacter(null) }, LinearLayout.LayoutParams(-2, dp(40)))
        }
        val sub = TextView(this).apply {
            text = "Pick someone to talk to. Tap and hold to edit or delete."
            textSize = 13f
            setTextColor(Neon.textDim)
            setPadding(0, dp(4), 0, dp(14))
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(dp(16), dp(16), dp(16), dp(8))
            addView(header)
            addView(sub)
            addView(ScrollView(this@CharactersActivity).apply {
                isVerticalScrollBarEnabled = false
                addView(list)
            }, LinearLayout.LayoutParams(-1, 0, 1f))
        })
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        list.removeAllViews()
        Store.characters(this).forEach { ch ->
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@CharactersActivity).apply {
                    text = ch.name; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Neon.textMain)
                })
                addView(TextView(this@CharactersActivity).apply {
                    text = ch.tagline; textSize = 13f; setTextColor(Neon.textDim); maxLines = 2
                })
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = Neon.rounded(this@CharactersActivity, Neon.card, 18, Neon.border)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                addView(Neon.avatar(this@CharactersActivity, ch.name, ch.color, 56))
                addView(texts, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(14) })
                setOnClickListener {
                    startActivity(Intent(this@CharactersActivity, ChatActivity::class.java).putExtra("id", ch.id))
                }
                setOnLongClickListener {
                    AlertDialog.Builder(this@CharactersActivity).setTitle(ch.name)
                        .setItems(arrayOf("Edit", "Delete")) { _, which ->
                            if (which == 0) editCharacter(ch) else confirmDelete(ch)
                        }.show()
                    true
                }
            }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        }
    }

    private fun confirmDelete(ch: Character) {
        AlertDialog.Builder(this).setMessage("Delete ${ch.name} and the chat history?")
            .setPositiveButton("Delete") { _, _ ->
                Store.saveCharacters(this, Store.characters(this).filter { it.id != ch.id })
                Store.deleteChat(this, ch.id)
                render()
            }
            .setNegativeButton("Keep", null).show()
    }

    private fun editCharacter(existing: Character?) {
        fun field(hint: String, value: String, multi: Boolean = false) = EditText(this).apply {
            this.hint = hint
            setText(value)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                (if (multi) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
            if (multi) { minLines = 3; gravity = Gravity.TOP }
        }
        val name = field("Name", existing?.name ?: "")
        val tagline = field("Short tagline", existing?.tagline ?: "")
        val personality = field("Personality and background (how they talk, what they like)", existing?.personality ?: "", true)
        val greeting = field("First message they send you", existing?.greeting ?: "", true)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            listOf(name, tagline, personality, greeting).forEach { addView(it) }
        }
        val scroll = ScrollView(this).apply { addView(form) }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "New character" else "Edit ${existing.name}")
            .setView(scroll)
            .setPositiveButton("Save") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isEmpty()) return@setPositiveButton
                val chars = Store.characters(this)
                val updated = Character(
                    existing?.id ?: UUID.randomUUID().toString(), n, tagline.text.toString().trim(),
                    personality.text.toString().trim().ifEmpty { "A friendly character." },
                    greeting.text.toString().trim().ifEmpty { "Hi! Nice to meet you." },
                    existing?.color ?: chars.size
                )
                val i = chars.indexOfFirst { it.id == updated.id }
                if (i >= 0) chars[i] = updated else chars.add(0, updated)
                Store.saveCharacters(this, chars)
                render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
