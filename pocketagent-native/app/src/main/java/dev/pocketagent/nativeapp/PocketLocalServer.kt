package dev.pocketagent.nativeapp

import java.net.ServerSocket
import java.net.Socket
import java.net.InetAddress
import java.util.UUID
import kotlin.concurrent.thread

/**
 * Explicitly started LAN status/API listener. It never starts automatically.
 * The chat endpoint intentionally reports unavailable until an inference engine is bundled.
 */
object PocketLocalServer {
    @Volatile private var listener: ServerSocket? = null
    @Volatile private var worker: Thread? = null
    @Volatile private var accessToken: String = UUID.randomUUID().toString().replace("-", "")

    @Synchronized
    fun start(): String {
        if (listener?.isClosed == false) return accessToken
        accessToken = UUID.randomUUID().toString().replace("-", "")
        val socket = ServerSocket(8080, 16, InetAddress.getByName("0.0.0.0"))
        listener = socket
        worker = thread(name = "PocketAgent-LAN", isDaemon = true) {
            while (!socket.isClosed) {
                try {
                    val client = socket.accept()
                    thread(name = "PocketAgent-client", isDaemon = true) { handle(client) }
                } catch (_: Exception) {
                    if (!socket.isClosed) stop()
                }
            }
        }
        return accessToken
    }

    @Synchronized
    fun stop() {
        try { listener?.close() } catch (_: Exception) { }
        listener = null
        worker = null
    }

    fun isRunning(): Boolean = listener?.isClosed == false

    private fun handle(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 5000
            val reader = socket.getInputStream().bufferedReader()
            val requestLine = reader.readLine().orEmpty()
            var auth = ""
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Authorization:", ignoreCase = true)) {
                    auth = line.substringAfter(":").trim()
                }
            }
            val path = requestLine.split(" ").getOrNull(1).orEmpty()
            val body = when {
                auth != "Bearer $accessToken" ->
                    "{\"error\":\"unauthorized\"}"
                path == "/status" ->
                    "{\"app\":\"PocketAgent\",\"server\":\"running\",\"inference\":\"not_installed\",\"port\":8080}"
                path == "/v1/chat/completions" ->
                    "{\"error\":\"Local inference engine is not installed yet. Downloading a GGUF file alone does not run it.\"}"
                else -> "{\"error\":\"not_found\"}"
            }
            val status = when {
                auth != "Bearer $accessToken" -> "401 Unauthorized"
                path == "/status" -> "200 OK"
                path == "/v1/chat/completions" -> "503 Service Unavailable"
                else -> "404 Not Found"
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            val output = socket.getOutputStream()
            output.write(
                ("HTTP/1.1 $status\r\nContent-Type: application/json; charset=utf-8\r\n" +
                    "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray()
            )
            output.write(bytes)
            output.flush()
        }
    }
}
