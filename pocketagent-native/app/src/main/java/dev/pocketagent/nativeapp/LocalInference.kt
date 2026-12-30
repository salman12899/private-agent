package dev.pocketagent.nativeapp

object LocalInference {
    init { System.loadLibrary("pocketllama") }
    @Volatile private var loadedPath: String? = null

    @Synchronized fun isLoaded(path: String): Boolean = loadedPath == path

    @Synchronized fun loadModel(path: String): String {
        if (loadedPath == path) return ""
        val error = nativeLoad(path)
        if (error.isEmpty()) loadedPath = path
        return error
    }

    fun generate(prompt: String, maxTokens: Int = 256): String = nativeGenerate(prompt, maxTokens)

    private external fun nativeLoad(path: String): String
    private external fun nativeGenerate(prompt: String, maxTokens: Int): String
}
