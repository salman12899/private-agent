package dev.pocketagent.nativeapp

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var transcript: TextView
    private lateinit var input: EditText
    private val prefs by lazy { getSharedPreferences("pocketagent_local", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        transcript.text = prefs.getString("chat_history", "")?.ifBlank {
            "PocketAgent\n\nOffline app foundation is ready. The local Qwen model runtime is not connected yet.\n"
        }
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 20)
        }

        val title = TextView(this).apply {
            text = "PocketAgent"
            textSize = 28f
            setTypeface(typeface, Typeface.BOLD)
        }
        page.addView(title)

        val subtitle = TextView(this).apply {
            text = "Private • on-device • no AI API key"
            textSize = 14f
            setPadding(0, 4, 0, 16)
        }
        page.addView(subtitle)

        val settingsButton = Button(this).apply {
            text = "Enable screen access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        page.addView(settingsButton)

        val readButton = Button(this).apply {
            text = "Read current screen"
            setOnClickListener { appendAgentMessage(readScreen()) }
        }
        page.addView(readButton)

        val scroll = ScrollView(this)
        transcript = TextView(this).apply {
            textSize = 15f
            setTextIsSelectable(true)
            setPadding(0, 16, 0, 16)
        }
        scroll.addView(transcript)
        page.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        input = EditText(this).apply {
            hint = "Message PocketAgent"
            minLines = 1
            maxLines = 4
        }
        page.addView(input)

        val send = Button(this).apply {
            text = "Send"
            setOnClickListener {
                val message = input.text.toString().trim()
                if (message.isNotEmpty()) {
                    appendUserMessage(message)
                    appendAgentMessage(
                        "The offline chat screen is ready, but the Qwen3-0.6B inference runtime still needs to be added. No message was sent to a cloud service."
                    )
                    input.text.clear()
                }
            }
        }
        page.addView(send)
        setContentView(page)
    }

    private fun readScreen(): String {
        val service = PocketAccessibilityService.instance
        return service?.readVisibleScreen()
            ?: "Screen access is off. Tap “Enable screen access” and enable PocketAgent in Android Accessibility settings."
    }

    private fun appendUserMessage(message: String) {
        transcript.append("\nYou: $message\n")
        saveHistory()
    }

    private fun appendAgentMessage(message: String) {
        transcript.append("\nPocketAgent: $message\n")
        saveHistory()
    }

    private fun saveHistory() {
        prefs.edit().putString("chat_history", transcript.text.toString()).apply()
    }
}
