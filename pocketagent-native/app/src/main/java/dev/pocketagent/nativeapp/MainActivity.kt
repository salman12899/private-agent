package dev.pocketagent.nativeapp

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.content.Intent
import android.view.Gravity
import android.widget.*
import java.io.File
import java.net.NetworkInterface

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("pocketagent_local", MODE_PRIVATE) }
    private lateinit var body: LinearLayout
    private lateinit var status: TextView
    private val ink = Color.rgb(30, 38, 54)
    private val grey = Color.rgb(112, 122, 140)
    private val purple = Color.rgb(91, 87, 230)
    private val bg = Color.rgb(246, 247, 251)

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); shell(); chat() }
    override fun onResume() { super.onResume(); if (::status.isInitialized) refresh() }

    private fun shell() {
        val root = LinearLayout(this).apply { orientation = 1; setPadding(d(18), d(18), d(18), d(12)); setBackgroundColor(bg) }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val menu = TextView(this).apply { text = "☰"; textSize = 27f; setTextColor(ink); setPadding(0, 0, d(18), 0); setOnClickListener { sideMenu() } }
        val brand = LinearLayout(this).apply { orientation = 1; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        brand.addView(txt("PocketAgent", 23f, ink, true)); brand.addView(txt("PRIVATE  •  ON-DEVICE", 10f, grey, true))
        bar.addView(menu); bar.addView(brand); root.addView(bar)
        status = txt("Ready to set up", 11f, grey); status.setPadding(0, d(12), 0, d(12)); root.addView(status)
        body = LinearLayout(this).apply { orientation = 1; layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        root.addView(body); setContentView(root)
    }

    private fun sideMenu() {
        AlertDialog.Builder(this).setTitle("PocketAgent")
            .setItems(arrayOf("Chat", "AI model library", "Local server", "Screen access", "About")) { _, n ->
                when (n) { 0 -> chat(); 1 -> models(); 2 -> server(); 3 -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); else -> about() }
            }.show()
    }

    private fun chat() {
        body.removeAllViews()
        body.addView(card { addView(txt("Your private AI space", 20f, ink, true)); addView(txt("Download a model from the menu to get started.", 13f, grey)); addView(txt(selectedText(), 12f, purple, true)) })
        val history = TextView(this).apply {
            text = prefs.getString("chat_history", "Welcome to PocketAgent.\n\nThe model downloader and server controls are available in the side menu. The local inference engine is not included in this build yet.")
            textSize = 14f; setTextColor(ink); setPadding(d(14), d(12), d(14), d(12)); setTextIsSelectable(true)
        }
        val scroll = ScrollView(this).apply { addView(history); layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }; body.addView(scroll)
        val input = EditText(this).apply { hint = "Write a message…"; minLines = 1; maxLines = 4; textSize = 14f; background = round(Color.WHITE, 14); setPadding(d(12), d(10), d(12), d(10)) }
        body.addView(input)
        body.addView(btn("Send", purple) {
            val m = input.text.toString().trim()
            if (m.isNotEmpty()) {
                history.append("\n\nYou: $m\nPocketAgent: Message received. The local inference engine is not installed yet, so no AI response can be generated in this build.\n")
                prefs.edit().putString("chat_history", history.text.toString()).apply(); input.text.clear(); scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
            }
        })
        refresh()
    }

    private fun models() {
        body.removeAllViews()
        body.addView(txt("AI model library", 22f, ink, true))
        body.addView(txt("Choose a model and confirm before downloading. GGUF files are stored privately inside the app.", 13f, grey))
        val scroll = ScrollView(this); val list = LinearLayout(this).apply { orientation = 1 }
        ModelCatalog.models.forEach { m ->
            list.addView(card {
                addView(txt(m.name, 17f, ink, true)); addView(txt("${m.family}  •  ${m.size}", 12f, purple, true)); addView(txt(m.note, 12f, grey))
                val file = File(getExternalFilesDir("models"), m.fileName); addView(txt(if (file.exists()) "Downloaded" else "Not downloaded", 11f, if (file.exists()) Color.rgb(25,145,100) else grey))
                addView(btn(if (file.exists()) "Select model" else "Download model", if (file.exists()) Color.rgb(25,145,100) else purple) {
                    if (file.exists()) { prefs.edit().putString("selected_model", m.fileName).apply(); Toast.makeText(this@MainActivity, "Selected ${m.name}", Toast.LENGTH_SHORT).show(); refresh() }
                    else confirmDownload(m.name, m.fileName, m.url, m.size)
                })
            })
        }
        list.addView(card {
            addView(txt("Custom GGUF", 17f, ink, true)); addView(txt("Paste a direct HTTPS link to a .gguf file.", 12f, grey))
            val link = EditText(this@MainActivity).apply { hint = "https://…/model.gguf"; textSize = 12f; setSingleLine(true) }; addView(link)
            addView(btn("Review download", ink) {
                val url = link.text.toString().trim(); val name = Uri.parse(url).lastPathSegment.orEmpty()
                if (!url.startsWith("https://") || !name.endsWith(".gguf", true) || name.contains("..")) Toast.makeText(this@MainActivity, "Enter a valid HTTPS link ending in .gguf", Toast.LENGTH_LONG).show()
                else confirmDownload("Custom model", name, url, "Unknown")
            })
        })
        scroll.addView(list); body.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f)); refresh()
    }

    private fun confirmDownload(title: String, name: String, url: String, size: String) {
        AlertDialog.Builder(this).setTitle("Download $title?")
            .setMessage("Approximate size: $size\nFile: $name\n\nLarge models may use several GB and may not fit in phone memory. Continue?")
            .setNegativeButton("No", null).setPositiveButton("Yes, download") { _, _ -> download(name, url) }.show()
    }

    private fun download(name: String, url: String) {
        try {
            val requestUri = Uri.parse(url.trim())
            require(requestUri.scheme == "https" && !requestUri.host.isNullOrBlank()) {
                "Model links must be valid HTTPS URLs."
            }
            val req = DownloadManager.Request(requestUri)
                .setTitle("PocketAgent • $name")
                .setDescription("Downloading GGUF model from its hosting repository")
                .setMimeType("application/octet-stream")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android) PocketAgent/1.0")
                .addRequestHeader("Accept", "application/octet-stream,*/*")
                .setDestinationInExternalFilesDir(this, "models", name)
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val downloadId = manager.enqueue(req)
            prefs.edit().putLong("last_download_id", downloadId).putString("last_download_name", name).apply()
            Toast.makeText(this, "Download queued. Keep Wi-Fi connected and check the Download Manager notification.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) { Toast.makeText(this, "Download failed: ${e.message}", Toast.LENGTH_LONG).show() }
    }

    private fun server() {
        body.removeAllViews(); body.addView(txt("Local server", 22f, ink, true))
        body.addView(txt("Start it manually when you need LAN access. It listens on port 8080 and requires a private bearer token.", 13f, grey))
        body.addView(card {
            addView(txt(if (PocketLocalServer.isRunning()) "● Server running" else "○ Server stopped", 18f, if (PocketLocalServer.isRunning()) Color.rgb(25,145,100) else grey, true))
            addView(txt("Port 8080  •  /status", 13f, ink, true))
            addView(txt("Phone address: ${ipAddress() ?: "Connect to Wi-Fi"}", 12f, grey))
            addView(btn(if (PocketLocalServer.isRunning()) "Stop server" else "Start server", purple) {
                if (PocketLocalServer.isRunning()) { PocketLocalServer.stop(); server() }
                else try {
                    val token = PocketLocalServer.start()
                    AlertDialog.Builder(this@MainActivity).setTitle("Server started")
                        .setMessage("Port: 8080\nBearer token (keep private):\n$token\n\nThe chat endpoint remains unavailable until the inference engine is added.")
                        .setPositiveButton("OK", null).show(); server()
                } catch (e: Exception) { Toast.makeText(this@MainActivity, "Could not start: ${e.message}", Toast.LENGTH_LONG).show() }
            })
        }); refresh()
    }

    private fun about() {
        AlertDialog.Builder(this).setTitle("About PocketAgent")
            .setMessage("This build includes the redesigned interface, a Qwen/Llama GGUF downloader, custom HTTPS GGUF downloads, explicit screen reading, and a manually controlled authenticated LAN status server. The llama.cpp inference runtime is not bundled yet. A downloaded model file cannot generate replies until that runtime is integrated.")
            .setPositiveButton("OK", null).show()
    }

    private fun selectedText(): String {
        val f = prefs.getString("selected_model", null) ?: return "No model selected"
        return if (File(getExternalFilesDir("models"), f).exists()) "Selected: $f" else "Selected model file is missing"
    }
    private fun refresh() {
        if (!::status.isInitialized) return
        status.text = when {
            PocketLocalServer.isRunning() -> "SERVER ON  •  PORT 8080"
            prefs.getString("selected_model", null) != null -> "MODEL SELECTED  •  INFERENCE ENGINE NOT INSTALLED"
            else -> "READY TO SET UP  •  OPEN THE MENU"
        }
    }
    private fun ipAddress(): String? = try {
        NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
            .firstOrNull { !it.isLoopbackAddress && it.hostAddress?.contains(':') == false }?.hostAddress
    } catch (_: Exception) { null }

    private fun card(block: LinearLayout.() -> Unit) = LinearLayout(this).apply {
        orientation = 1; setPadding(d(15), d(13), d(15), d(13)); background = round(Color.WHITE, 17)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(9); bottomMargin = d(3) }; block()
    }
    private fun txt(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD); setPadding(0, d(3), 0, d(3))
    }
    private fun btn(s: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; textSize = 14f; setTextColor(Color.WHITE); background = round(color, 12)
        setOnClickListener { action() }
    }
    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = d(radius).toFloat() }
    private fun d(n: Int) = (n * resources.displayMetrics.density).toInt()
}
