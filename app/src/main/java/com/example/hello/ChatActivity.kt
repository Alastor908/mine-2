package com.example.hello

import android.app.Activity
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
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Chat with one character. The conversation is saved on the phone. */
class ChatActivity : Activity() {

    private lateinit var character: Character
    private lateinit var history: MutableList<Pair<String, String>>
    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: Button
    private var busy = false

    private val prefs by lazy { getSharedPreferences("companion", MODE_PRIVATE) }
    private fun dp(v: Int) = Neon.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra("id")
        character = Store.characters(this).firstOrNull { it.id == id } ?: run { finish(); return }
        history = Store.history(this, character.id)

        val back = TextView(this).apply {
            text = "‹"
            textSize = 34f
            setTextColor(Neon.cyan)
            setPadding(0, 0, dp(12), dp(4))
            setOnClickListener { finish() }
        }
        val names = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@ChatActivity).apply {
                text = character.name; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Neon.textMain)
            })
            addView(TextView(this@ChatActivity).apply {
                text = character.tagline; textSize = 12f; setTextColor(Neon.textDim); maxLines = 1
            })
        }
        val restart = Button(this).apply {
            text = "Restart"
            isAllCaps = false
            textSize = 13f
            setTextColor(Neon.textMain)
            background = Neon.rounded(this@ChatActivity, Color.parseColor("#262D4D"), 12, Neon.violet)
            minWidth = 0; minimumWidth = 0
            setOnClickListener { restartChat() }
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(back)
            addView(Neon.avatar(this@ChatActivity, character.name, character.color, 44))
            addView(names, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
            addView(restart, LinearLayout.LayoutParams(-2, dp(40)))
        }

        chat = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(chat) }

        input = EditText(this).apply {
            hint = "Message ${character.name}…"
            setHintTextColor(Neon.textDim)
            setTextColor(Neon.textMain)
            textSize = 16f
            maxLines = 4
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background = Neon.rounded(this@ChatActivity, Neon.card, 16, Neon.violet)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        send = Button(this).apply {
            text = "SEND"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Neon.violet, Neon.cyan))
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
            setPadding(dp(16), dp(12), dp(16), dp(8))
            addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(inputRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        })

        if (history.isEmpty()) {
            history.add("assistant" to character.greeting)
            Store.saveHistory(this, character.id, history)
        }
        history.forEach { (role, text) -> addBubble(text, role == "user") }
    }

    private fun restartChat() {
        history.clear()
        history.add("assistant" to character.greeting)
        Store.saveHistory(this, character.id, history)
        chat.removeAllViews()
        addBubble(character.greeting, user = false)
    }

    private fun addBubble(text: String, user: Boolean): TextView {
        val tv = TextView(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(Neon.textMain)
            setTextIsSelectable(true)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = if (user)
                GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Neon.violet, Color.parseColor("#4F6BFF")))
                    .apply { cornerRadius = dp(18).toFloat() }
            else Neon.rounded(this@ChatActivity, Neon.card, 18, Neon.border)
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
        if (key.isEmpty()) {
            addBubble("(Add your OpenRouter key first: go back and tap Settings.)", user = false)
            return
        }
        input.text.clear()
        addBubble(text, user = true)
        history.add("user" to text)
        val typing = addBubble("${character.name} is typing…", user = false).apply { setTextColor(Neon.textDim) }
        setBusy(true)

        val model = prefs.getString("model", Neon.DEFAULT_MODEL) ?: Neon.DEFAULT_MODEL
        Thread {
            val result = try { Result.success(callApi(key, model)) } catch (e: Exception) { Result.failure(e) }
            runOnUiThread {
                chat.removeView(typing)
                result.onSuccess { reply ->
                    history.add("assistant" to reply)
                    Store.saveHistory(this, character.id, history)
                    addBubble(reply, user = false)
                }.onFailure { e ->
                    history.removeLastOrNull() // lets you send the same message again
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

    private fun systemPrompt() =
        "You are ${character.name}, a character in a role-play chat. ${character.personality}\n\n" +
        "Stay in character at all times and reply the way ${character.name} would. Write natural, conversational " +
        "messages of one to three short paragraphs. You may use *actions* in asterisks sparingly. " +
        "Don't mention being an AI unless the user sincerely asks. Keep the conversation friendly and " +
        "suitable for a general audience: no explicit sexual content, and no help with anything harmful."

    private fun callApi(key: String, model: String): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", systemPrompt()))
        history.takeLast(30).forEach { (role, content) ->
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

            val content = JSONObject(text).optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content")
            if (content.isNullOrBlank()) throw RuntimeException("No reply came back. Try sending again.")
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
            404 -> "That model isn't available. Try \"${Neon.DEFAULT_MODEL}\" in Settings."
            429 -> "Free models are rate-limited. Wait a minute and try again."
            else -> "Error $code" + (detail?.let { ": ${it.take(200)}" } ?: "")
        }
    }
}
