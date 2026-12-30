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
import android.os.StatFs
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
            .setItems(arrayOf("Chat", "AI model library", "Local server", "Screen access", "Download diagnostics", "About")) { _, n ->
                when (n) { 0 -> chat(); 1 -> models(); 2 -> server(); 3 -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); 4 -> diagnosticsScreen(); else -> about() }
            }.show()
    }

    private fun chat() {
        body.removeAllViews()
        body.addView(card {
            addView(txt("Your private AI space", 20f, ink, true))
            addView(txt("Runs the selected GGUF model locally on this phone. Once downloaded, chatting does not need internet.", 13f, grey))
            addView(txt(selectedText(), 12f, purple, true))
        })
        val history = TextView(this).apply {
            text = prefs.getString("chat_history", "Welcome to PocketAgent.\nSelect a downloaded model from AI model library, then send a message.\n")
            textSize = 14f; setTextColor(ink); setPadding(d(14), d(12), d(14), d(12)); setTextIsSelectable(true)
        }
        val scroll = ScrollView(this).apply { addView(history); layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }
        body.addView(scroll)
        val input = EditText(this).apply {
            hint = "Message your local AI…"; minLines = 1; maxLines = 4; textSize = 14f
            background = round(Color.WHITE, 14); setPadding(d(12), d(10), d(12), d(10))
        }
        body.addView(input)
        val sendButton = btn("Send to local AI", purple) {
            val message = input.text.toString().trim()
            if (message.isNotEmpty()) {
                val selected = prefs.getString("selected_model", null)
                if (selected.isNullOrBlank()) {
                    Toast.makeText(this@MainActivity, "Choose a downloaded model in AI model library first.", Toast.LENGTH_LONG).show()
                    return@btn
                }
                val modelFile = File(getExternalFilesDir("models"), selected)
                if (!modelFile.isFile || modelFile.length() < 1024L * 1024L) {
                    Toast.makeText(this@MainActivity, "The selected model file is missing or incomplete.", Toast.LENGTH_LONG).show()
                    return@btn
                }
                if (!LocalInference.isLoaded(modelFile.absolutePath)) {
                    Toast.makeText(this@MainActivity, "Model is not loaded. Open AI model library and tap Load model now.", Toast.LENGTH_LONG).show()
                    return@btn
                }
                history.append("\nYou: " + message + "\nPocketAgent: Generating locally…\n")
                prefs.edit().putString("chat_history", history.text.toString()).apply()
                input.text.clear()
                val promptText = message
                activeSendButton?.isEnabled = false
                scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
                Thread {
                    val result = try {
                        val loadError = LocalInference.loadModel(modelFile.absolutePath, cacheDir.absolutePath, 256)
                        if (loadError.isNotEmpty()) loadError else LocalInference.generate(promptText, 256)
                    } catch (e: Throwable) {
                        "ERROR: " + e.javaClass.simpleName + ": " + (e.message ?: "Local inference failed")
                    }
                    runOnUiThread {
                        val current = history.text.toString().replace("PocketAgent: Loading model / generating locally…\n", "")
                        history.text = current + "PocketAgent: " + result + "\n"
                        prefs.edit().putString("chat_history", history.text.toString()).apply()
                        activeSendButton?.isEnabled = true
                        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
                    }
                }.start()
            }
        }
        activeSendButton = sendButton
        body.addView(sendButton)
        refresh()
    }

    private var activeSendButton: Button? = null
    @Volatile private var modelLoadInProgress = false

    private fun loadModelIntoMemory(file: File, modelName: String) {
        if (modelLoadInProgress) {
            Toast.makeText(this, "A model is already loading.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!file.isFile || file.length() < 1024L * 1024L) {
            AlertDialog.Builder(this).setTitle("Cannot load model")
                .setMessage("The GGUF file is missing or appears incomplete. Download it again or import the complete file.")
                .setPositiveButton("OK", null).show()
            return
        }
        modelLoadInProgress = true
        Toast.makeText(this, "Loading $modelName into phone memory…", Toast.LENGTH_LONG).show()
        Thread {
            val result = try {
                LocalInference.loadModel(file.absolutePath, cacheDir.absolutePath, 256)
            } catch (e: Throwable) {
                "ERROR: ${e.javaClass.simpleName}: ${e.message ?: "Native inference library could not load"}"
            }
            runOnUiThread {
                modelLoadInProgress = false
                if (result.isEmpty()) {
                    prefs.edit().putString("selected_model", file.name).apply()
                    AlertDialog.Builder(this@MainActivity).setTitle("Model loaded successfully")
                        .setMessage("$modelName is now loaded in memory. Chat responses will be generated by this model on this phone.")
                        .setPositiveButton("Open chat") { _, _ -> chat() }
                        .setNegativeButton("Stay here", null).show()
                } else {
                    AlertDialog.Builder(this@MainActivity).setTitle("Model failed to load")
                        .setMessage(result + "\n\nCheck that the GGUF download is complete, that this model is supported, and that enough memory is available. Try Qwen3 0.6B if a larger model fails.")
                        .setPositiveButton("OK", null).show()
                }
                refresh()
            }
        }.start()
    }

    private fun models() {
        body.removeAllViews()
        body.addView(txt("AI model library", 22f, ink, true))
        body.addView(txt("Choose a model. If Download Manager fails, use the browser button, download the file, then import the .litertlm here.", 13f, grey))
        body.addView(card {
            addView(txt("Download diagnostics", 16f, ink, true))
            addView(txt(downloadDiagnostics(), 12f, grey))
            addView(btn("Refresh diagnostics", ink) { models() })
            addView(btn("Import downloaded .litertlm file", purple) { importModelFile() })
        })
        val scroll = ScrollView(this); val list = LinearLayout(this).apply { orientation = 1 }
        ModelCatalog.models.forEach { m ->
            list.addView(card {
                addView(txt(m.name, 17f, ink, true)); addView(txt("${m.family}  •  ${m.size}", 12f, purple, true)); addView(txt(m.note, 12f, grey))
                val file = File(getExternalFilesDir("models"), m.fileName); addView(txt(if (file.exists()) "Downloaded" else "Not downloaded", 11f, if (file.exists()) Color.rgb(25,145,100) else grey))
                addView(btn(if (file.exists()) "Select model" else "Download model", if (file.exists()) Color.rgb(25,145,100) else purple) {
                    if (file.exists()) {
                        prefs.edit().putString("selected_model", m.fileName).apply()
                        Toast.makeText(this@MainActivity, "Selected ${m.name}", Toast.LENGTH_SHORT).show()
                        refresh()
                    } else confirmDownload(m.name, m.fileName, m.url, m.size)
                })
                if (file.exists()) {
                    addView(btn(if (LocalInference.isLoaded(file.absolutePath)) "Model loaded ✓" else "Load model now", purple) {
                        loadModelIntoMemory(file, m.name)
                    })
                }
                addView(btn("Open model link in browser", ink) { openInBrowser(m.url) })
            })
        }
        list.addView(card {
            addView(txt("Custom GGUF", 17f, ink, true)); addView(txt("Paste a direct HTTPS link to a .litertlm file.", 12f, grey))
            val link = EditText(this@MainActivity).apply { hint = "https://…/model.litertlm"; textSize = 12f; setSingleLine(true) }; addView(link)
            addView(btn("Review download", ink) {
                val url = link.text.toString().trim(); val name = Uri.parse(url).lastPathSegment.orEmpty()
                if (!url.startsWith("https://") || !name.endsWith(".litertlm", true) || name.contains("..")) Toast.makeText(this@MainActivity, "Enter a valid HTTPS link ending in .litertlm", Toast.LENGTH_LONG).show()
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



    private fun diagnosticsScreen() {
        body.removeAllViews()
        body.addView(txt("Download diagnostics", 22f, ink, true))
        body.addView(card {
            addView(txt(downloadDiagnostics(), 13f, ink))
            addView(btn("Refresh", purple) { diagnosticsScreen() })
            addView(btn("Import downloaded .litertlm file", ink) { importModelFile() })
        })
        body.addView(txt("If the error is an HTTP response or redirect, use the browser option in AI model library. After the browser finishes, return here and import the .litertlm file.", 13f, grey))
    }

    private fun openInBrowser(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
            startActivity(Intent.createChooser(intent, "Download model with browser"))
        } catch (e: Exception) {
            Toast.makeText(this, "No browser found: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun importModelFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try { startActivityForResult(intent, 4107) }
        catch (e: Exception) { Toast.makeText(this, "Could not open file picker: ${e.message}", Toast.LENGTH_LONG).show() }
    }

    @Deprecated("Platform document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 4107 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            val displayName = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: "imported-model.litertlm"
            require(displayName.endsWith(".litertlm", true)) { "Choose a .litertlm model file. GGUF files are not supported by this runtime." }
            val dir = File(getExternalFilesDir("models"), "").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(dir, safeName)
            contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Android could not open the selected file.")
            prefs.edit().putString("selected_model", safeName).apply()
            Toast.makeText(this, "Imported $safeName", Toast.LENGTH_LONG).show()
            models()
        } catch (e: Exception) {
            Toast.makeText(this, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun downloadDiagnostics(): String {
        val freeBytes = try { StatFs(filesDir.absolutePath).availableBytes } catch (_: Exception) { -1L }
        val freeText = if (freeBytes >= 0) String.format("%.2f GB", freeBytes / 1_000_000_000.0) else "unavailable"
        val id = prefs.getLong("last_download_id", -1L)
        val name = prefs.getString("last_download_name", "unknown") ?: "unknown"
        if (id < 0) return "Last download: none recorded.\nAvailable app storage: $freeText"
        return try {
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                if (!cursor.moveToFirst()) return "Download record not found (ID $id).\nFile: $name\nAvailable app storage: $freeText"
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                val got = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val progress = if (total > 0) "${got / 1000000} / ${total / 1000000} MB" else "${got / 1000000} MB downloaded"
                val state = when (status) {
                    DownloadManager.STATUS_PENDING -> "Pending"
                    DownloadManager.STATUS_RUNNING -> "Running"
                    DownloadManager.STATUS_PAUSED -> "Paused: ${pauseReason(reason)}"
                    DownloadManager.STATUS_SUCCESSFUL -> "Successful"
                    DownloadManager.STATUS_FAILED -> "FAILED: ${failureReason(reason)} (code $reason)"
                    else -> "Unknown status $status, reason $reason"
                }
                "File: $name\nStatus: $state\nProgress: $progress\nAvailable app storage: $freeText"
            }
        } catch (e: Exception) {
            "Could not read Download Manager: ${e.javaClass.simpleName}: ${e.message}\nAvailable app storage: $freeText"
        }
    }

    private fun failureReason(reason: Int): String = when (reason) {
        DownloadManager.ERROR_CANNOT_RESUME -> "Cannot resume; retry"
        DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Storage destination unavailable"
        DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "File already exists"
        DownloadManager.ERROR_FILE_ERROR -> "Storage/file write error"
        DownloadManager.ERROR_HTTP_DATA_ERROR -> "Network data error"
        DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough storage"
        DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Too many redirects from host"
        DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Unsupported HTTP response from host"
        DownloadManager.ERROR_UNKNOWN -> "Unknown Download Manager error"
        else -> "Download Manager error"
    }

    private fun pauseReason(reason: Int): String = when (reason) {
        DownloadManager.PAUSED_WAITING_FOR_NETWORK -> "waiting for network"
        DownloadManager.PAUSED_WAITING_TO_RETRY -> "waiting to retry"
        DownloadManager.PAUSED_QUEUED_FOR_WIFI -> "queued for Wi-Fi"
        else -> "reason $reason"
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
                        .setMessage("Port: 8080\nBearer token (keep private):\n$token\n\nThe LAN chat endpoint is not connected to the on-device inference engine yet.")
                        .setPositiveButton("OK", null).show(); server()
                } catch (e: Exception) { Toast.makeText(this@MainActivity, "Could not start: ${e.message}", Toast.LENGTH_LONG).show() }
            })
        }); refresh()
    }

    private fun about() {
        AlertDialog.Builder(this).setTitle("About PocketAgent")
            .setMessage("This build uses Google's LiteRT-LM runtime for on-device .litertlm inference. After the .litertlm model is downloaded and loaded, chat generation runs locally on the phone without an API key or internet connection. Model weights remain separate from the APK. CPU inference is enabled for arm64-v8a.")
            .setPositiveButton("OK", null).show()
    }

    private fun selectedText(): String {
        val f = prefs.getString("selected_model", null) ?: return "No model selected"
        return if (File(getExternalFilesDir("models"), f).exists()) "Selected: $f" else "Selected model file is missing"
    }
    private fun refresh() {
        if (!::status.isInitialized) return
        val selected = prefs.getString("selected_model", null)
        val selectedFile = selected?.let { File(getExternalFilesDir("models"), it) }
        status.text = when {
            PocketLocalServer.isRunning() -> "SERVER ON  •  PORT 8080"
            selectedFile != null && selectedFile.isFile && LocalInference.isLoaded(selectedFile.absolutePath) -> "MODEL LOADED  •  OFFLINE AI READY"
            selectedFile != null && selectedFile.isFile -> "MODEL DOWNLOADED  •  TAP LOAD MODEL IN LIBRARY"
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
