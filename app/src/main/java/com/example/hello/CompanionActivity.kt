package com.example.hello

import android.app.Activity
import android.app.AlertDialog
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
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Chat screen for an AI companion that talks to a model through OpenRouter. */
class CompanionActivity : Activity() {

    private val violet = Color.parseColor("#7C4DFF")
    private val cyan = Color.parseColor("#00E5FF")
    private val card = Color.parseColor("#1B2038")
    private val textMain = Color.parseColor("#EAF0FF")
    private val textDim = Color.parseColor("#8A94B8")

    private val history = mutableListOf<Pair<String, String>>() // role to content
    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: Button
    private var busy = false

    private val prefs by lazy { getSharedPreferences("companion", MODE_PRIVATE) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val title = TextView(this).apply {
            text = "COMPANION"
            textSize = 24f
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            letterSpacing = 0.12f
            setTextColor(cyan)
            setShadowLayer(20f, 0f, 0f, cyan)
        }
        fun small(label: String, click: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTextColor(textMain)
            background = rounded(Color.parseColor("#262D4D"), 12, violet)
            minWidth = 0; minimumWidth = 0
            setOnClickListener { click() }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(small("Clear") { clearChat() }, LinearLayout.LayoutParams(-2, dp(40)).apply { marginEnd = dp(8) })
            addView(small("Settings") { showSettings() }, LinearLayout.LayoutParams(-2, dp(40)))
        }

        chat = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(chat)
        }

        input = EditText(this).apply {
            hint = "Message your companion…"
            setHintTextColor(textDim)
            setTextColor(textMain)
            textSize = 16f
            maxLines = 4
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = rounded(card, 16, violet)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        send = Button(this).apply {
            text = "SEND"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(violet, cyan))
                .apply { cornerRadius = dp(16).toFloat() }
            setOnClickListener { sendMessage() }
        }
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(input, LinearLayout.LayoutParams(0, -2, 1f))
            addView(send, LinearLayout.LayoutParams(dp(84), dp(50)).apply { marginStart = dp(10) })
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(dp(16), dp(16), dp(16), dp(8))
            addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(inputRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        })

        greet()
        if (prefs.getString("key", "").isNullOrEmpty()) {
            addBubble("To start chatting, tap Settings and paste your OpenRouter API key.", user = false)
        }
    }

    private fun greet() {
        addBubble("Hi! I'm your companion. Ask me anything, or just talk.", user = false)
    }

    private fun clearChat() {
        history.clear()
        chat.removeAllViews()
        greet()
    }

    private fun addBubble(text: String, user: Boolean): TextView {
        val tv = TextView(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(textMain)
            setTextIsSelectable(true)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = if (user)
                GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(violet, Color.parseColor("#4F6BFF")))
                    .apply { cornerRadius = dp(18).toFloat() }
            else rounded(card, 18, Color.parseColor("#2A3158"))
            maxWidth = (resources.displayMetrics.widthPixels * 0.8f).toInt()
        }
        chat.addView(tv, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = if (user) Gravity.END else Gravity.START
            bottomMargin = dp(10)
        })
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        return tv
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty() || busy) return
        val key = prefs.getString("key", "") ?: ""
        if (key.isEmpty()) { showSettings(); return }

        input.text.clear()
        addBubble(text, user = true)
        history.add("user" to text)
        val thinking = addBubble("…", user = false).apply { setTextColor(textDim) }
        setBusy(true)

        val model = prefs.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        Thread {
            val result = try { Result.success(callApi(key, model)) } catch (e: Exception) { Result.failure(e) }
            runOnUiThread {
                chat.removeView(thinking)
                result.onSuccess { reply ->
                    history.add("assistant" to reply)
                    addBubble(reply, user = false)
                }.onFailure { e ->
                    history.removeLastOrNull() // let the user retry the same message
                    addBubble(e.message ?: "Something went wrong.", user = false)
                }
                setBusy(false)
            }
        }.start()
    }

    private fun setBusy(b: Boolean) {
        busy = b
        send.isEnabled = !b
        send.alpha = if (b) 0.5f else 1f
    }

    private fun callApi(key: String, model: String): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
        history.takeLast(20).forEach { (role, content) ->
            messages.put(JSONObject().put("role", role).put("content", content))
        }
        val body = JSONObject().put("model", model).put("messages", messages).toString()

        val conn = URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20_000
            conn.readTimeout = 90_000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $key")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("X-Title", "Neon Screen")
            conn.outputStream.use { it.write(body.toByteArray()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw RuntimeException(friendlyError(code, text))

            val json = JSONObject(text)
            val content = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            if (content.isNullOrBlank()) throw RuntimeException("The model sent an empty reply. Try again.")
            return content.trim()
        } finally {
            conn.disconnect()
        }
    }

    private fun friendlyError(code: Int, body: String): String {
        val detail = try { JSONObject(body).optJSONObject("error")?.optString("message") } catch (e: Exception) { null }
        return when (code) {
            401 -> "OpenRouter rejected the key. Check it in Settings."
            402 -> "That model needs credits. Pick a free model in Settings."
            404 -> "That model isn't available. Try \"$DEFAULT_MODEL\" in Settings."
            429 -> "Free models are rate-limited. Wait a minute and try again."
            else -> "Error $code" + (detail?.let { ": ${it.take(200)}" } ?: "")
        }
    }

    private fun showSettings() {
        val keyBox = EditText(this).apply {
            hint = if (prefs.getString("key", "").isNullOrEmpty()) "OpenRouter API key" else "Key saved - leave blank to keep it"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine()
        }
        val modelBox = EditText(this).apply {
            hint = DEFAULT_MODEL
            setText(prefs.getString("model", DEFAULT_MODEL))
            setSingleLine()
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(TextView(this@CompanionActivity).apply { text = "API key (from openrouter.ai)" })
            addView(keyBox)
            addView(TextView(this@CompanionActivity).apply { text = "Model"; setPadding(0, dp(12), 0, 0) })
            addView(modelBox)
            addView(TextView(this@CompanionActivity).apply {
                text = "\"$DEFAULT_MODEL\" picks a free model automatically. Your key is stored only on this phone."
                textSize = 12f
                setPadding(0, dp(10), 0, 0)
            })
        }
        AlertDialog.Builder(this)
            .setTitle("Companion settings")
            .setView(form)
            .setPositiveButton("Save") { _, _ ->
                val edit = prefs.edit()
                val k = keyBox.text.toString().trim()
                if (k.isNotEmpty()) edit.putString("key", k)
                edit.putString("model", modelBox.text.toString().trim().ifEmpty { DEFAULT_MODEL })
                edit.apply()
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    companion object {
        const val DEFAULT_MODEL = "openrouter/free"
        const val SYSTEM_PROMPT =
            "You are a friendly, upbeat personal companion living inside the user's phone app. " +
            "Help with everyday things: questions, planning, writing, ideas, or just chatting. " +
            "Keep replies short and easy to read on a phone unless the user asks for detail. " +
            "If you're not sure about something, say so."
    }
}
