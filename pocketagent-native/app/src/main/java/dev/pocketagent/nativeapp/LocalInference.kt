package dev.pocketagent.nativeapp

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig

/**
 * Real on-device inference using Google's LiteRT-LM runtime.
 * Models are .litertlm files; GGUF is intentionally not accepted here.
 */
object LocalInference {
    @Volatile private var loadedPath: String? = null
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    @Synchronized
    fun isLoaded(path: String): Boolean = loadedPath == path && engine != null && conversation != null

    @Synchronized
    fun loadModel(path: String, cacheDir: String, maxOutputTokens: Int = 256): String {
        if (isLoaded(path)) return ""
        releaseCurrent()

        val modelFile = java.io.File(path)
        if (!modelFile.isFile || modelFile.length() < 100L * 1024L * 1024L) {
            return "The selected .litertlm file is missing or too small to be a complete model."
        }

        val candidate = try {
            Engine(
                EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.CPU(),
                    cacheDir = cacheDir
                )
            )
        } catch (e: Throwable) {
            return "LiteRT engine creation failed: ${e.javaClass.simpleName}: ${e.message ?: "No details"}"
        }

        var initialized = false
        try {
            candidate.initialize()
            initialized = true
            val chat = candidate.createConversation(
                ConversationConfig(maxOutputToken = maxOutputTokens)
            )
            engine = candidate
            conversation = chat
            loadedPath = modelFile.absolutePath
            return ""
        } catch (e: Throwable) {
            // LiteRT requires closing an engine only if initialize() completed.
            if (initialized) {
                try { candidate.close() } catch (_: Throwable) {}
            }
            return "LiteRT model loading failed: ${e.javaClass.simpleName}: ${e.message ?: "No details"}"
        }
    }

    @Synchronized
    fun generate(prompt: String, maxTokens: Int = 256): String {
        val activeConversation = conversation
            ?: return "ERROR: No LiteRT model is loaded. Load the .litertlm model first."
        return try {
            activeConversation.sendMessage(prompt).text
        } catch (e: Throwable) {
            "ERROR: LiteRT generation failed: ${e.javaClass.simpleName}: ${e.message ?: "No details"}"
        }
    }

    @Synchronized
    private fun releaseCurrent() {
        try { conversation?.close() } catch (_: Throwable) {}
        conversation = null
        try { engine?.close() } catch (_: Throwable) {}
        engine = null
        loadedPath = null
    }
}
