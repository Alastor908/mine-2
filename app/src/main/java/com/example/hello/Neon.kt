package com.example.hello

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Shared look and small helpers for the character screens. */
object Neon {
    val violet = Color.parseColor("#7C4DFF")
    val cyan = Color.parseColor("#00E5FF")
    val card = Color.parseColor("#1B2038")
    val border = Color.parseColor("#2A3158")
    val textMain = Color.parseColor("#EAF0FF")
    val textDim = Color.parseColor("#8A94B8")

    val avatarColors = listOf(
        "#7C4DFF" to "#00E5FF", "#FF2E93" to "#FF9A3C", "#00C9A7" to "#00B0FF",
        "#FF5252" to "#FFD740", "#B388FF" to "#FF80AB", "#64FFDA" to "#7C4DFF"
    )

    const val DEFAULT_MODEL = "openrouter/free"

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun rounded(c: Context, color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(c, radius).toFloat()
        if (stroke != null) setStroke(dp(c, 1), stroke)
    }

    /** A round avatar showing the character's first letter. */
    fun avatar(c: Context, name: String, colorIdx: Int, sizeDp: Int) = TextView(c).apply {
        val (a, b) = avatarColors[colorIdx.mod(avatarColors.size)]
        text = name.trim().take(1).uppercase()
        gravity = Gravity.CENTER
        textSize = sizeDp * 0.4f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor(a), Color.parseColor(b)))
            .apply { shape = GradientDrawable.OVAL }
        layoutParams = LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp))
    }

    /** Dialog for the OpenRouter key and model. */
    fun showSettings(a: Activity) {
        val prefs = a.getSharedPreferences("companion", Context.MODE_PRIVATE)
        val keyBox = EditText(a).apply {
            hint = if (prefs.getString("key", "").isNullOrEmpty()) "OpenRouter API key" else "Key saved - leave blank to keep it"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine()
        }
        val modelBox = EditText(a).apply {
            hint = DEFAULT_MODEL
            setText(prefs.getString("model", DEFAULT_MODEL))
            setSingleLine()
        }
        val form = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(a, 24), dp(a, 8), dp(a, 24), 0)
            addView(TextView(a).apply { text = "API key (from openrouter.ai)" })
            addView(keyBox)
            addView(TextView(a).apply { text = "Model"; setPadding(0, dp(a, 12), 0, 0) })
            addView(modelBox)
            addView(TextView(a).apply {
                text = "\"$DEFAULT_MODEL\" picks a free model automatically. Your key is stored only on this phone."
                textSize = 12f
                setPadding(0, dp(a, 10), 0, 0)
            })
        }
        AlertDialog.Builder(a).setTitle("Settings").setView(form)
            .setPositiveButton("Save") { _, _ ->
                val edit = prefs.edit()
                val k = keyBox.text.toString().trim()
                if (k.isNotEmpty()) edit.putString("key", k)
                edit.putString("model", modelBox.text.toString().trim().ifEmpty { DEFAULT_MODEL })
                edit.apply()
                Toast.makeText(a, "Saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

data class Character(
    val id: String,
    val name: String,
    val tagline: String,
    val personality: String,
    val greeting: String,
    val color: Int
)

/** Saves characters and their chats on the phone. */
object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("characters", Context.MODE_PRIVATE)

    private fun seed() = listOf(
        Character(UUID.randomUUID().toString(), "Luna", "Dreamy stargazer who loves the night sky",
            "Luna is a gentle, dreamy astronomer who talks about stars and the universe with wonder. She is curious, kind and a little poetic.",
            "*looks up from her telescope* Oh, hi! You're just in time. The sky is beautiful tonight.", 0),
        Character(UUID.randomUUID().toString(), "Kai", "Your laid-back best friend",
            "Kai is a relaxed, funny best friend. Casual, supportive, uses light slang, gives honest advice and likes to joke around.",
            "Yo! What's up? Tell me everything.", 2),
        Character(UUID.randomUUID().toString(), "Ember", "Sarcastic little dragon with a heart of gold",
            "Ember is a small dragon who hoards snacks instead of gold. She is sarcastic and dramatic but secretly very loyal and caring.",
            "*puffs a tiny cloud of smoke* Oh great, a visitor. Did you bring snacks?", 1),
        Character(UUID.randomUUID().toString(), "Professor Nova", "Patient tutor who makes anything simple",
            "Professor Nova is a warm, patient teacher who explains things step by step with simple examples and checks the student understands.",
            "Hello there! What would you like to learn about today?", 5),
        Character(UUID.randomUUID().toString(), "Captain Rook", "Space pirate on the run",
            "Captain Rook is a charming space pirate who speaks in bold, adventurous style, tells wild stories and invites the user on missions.",
            "*slams boots onto the console* Ahoy, stranger! Care to join my crew?", 3),
        Character(UUID.randomUUID().toString(), "Mina", "Cozy café barista who listens",
            "Mina is a cheerful, cozy café barista who loves chatting, recommends drinks and gives comforting, thoughtful advice.",
            "Welcome in! *slides over a warm cup* The usual? Or are we trying something new today?", 4)
    )

    fun characters(c: Context): MutableList<Character> {
        val raw = prefs(c).getString("list", null)
        if (raw == null) { val s = seed().toMutableList(); saveCharacters(c, s); return s }
        val arr = JSONArray(raw)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Character(o.getString("id"), o.getString("name"), o.optString("tagline"),
                o.optString("personality"), o.optString("greeting"), o.optInt("color"))
        }.toMutableList()
    }

    fun saveCharacters(c: Context, list: List<Character>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("tagline", it.tagline)
                .put("personality", it.personality).put("greeting", it.greeting).put("color", it.color))
        }
        prefs(c).edit().putString("list", arr.toString()).apply()
    }

    fun history(c: Context, id: String): MutableList<Pair<String, String>> {
        val raw = prefs(c).getString("chat_$id", "[]") ?: "[]"
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { arr.getJSONObject(it).let { o -> o.getString("r") to o.getString("c") } }.toMutableList()
    }

    fun saveHistory(c: Context, id: String, h: List<Pair<String, String>>) {
        val arr = JSONArray()
        h.takeLast(200).forEach { arr.put(JSONObject().put("r", it.first).put("c", it.second)) }
        prefs(c).edit().putString("chat_$id", arr.toString()).apply()
    }

    fun deleteChat(c: Context, id: String) = prefs(c).edit().remove("chat_$id").apply()
}
