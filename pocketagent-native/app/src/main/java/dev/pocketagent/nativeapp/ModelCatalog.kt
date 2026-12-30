package dev.pocketagent.nativeapp

data class ModelOption(
    val name: String,
    val family: String,
    val size: String,
    val note: String,
    val fileName: String,
    val url: String
)

object ModelCatalog {
    // Official Google AI Edge LiteRT-LM INT4 artifact.
    // This is a .litertlm model, not GGUF, and requires LiteRT-LM 0.19.0+.
    val models = listOf(
        ModelOption(
            "Qwen3 0.6B • LiteRT INT4",
            "Qwen / Google AI Edge",
            "~329 MB",
            "Phone-oriented INT4 LiteRT model. CPU backend; no GGUF or llama.cpp required.",
            "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"
        )
    )
}
