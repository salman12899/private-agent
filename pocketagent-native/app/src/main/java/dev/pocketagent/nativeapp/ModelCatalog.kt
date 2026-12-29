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
    val models = listOf(
        ModelOption(
            "Qwen3 0.6B", "Qwen", "~484 MB", "Best starting point for a phone",
            "Qwen3-0.6B-Q4_K_M.gguf",
            "https://huggingface.co/tensorblock/Qwen_Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf"
        ),
        ModelOption(
            "Qwen2.5 1.5B Instruct", "Qwen", "~1.12 GB", "More capable; needs more memory",
            "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf"
        ),
        ModelOption(
            "Llama 3.2 1B Instruct", "Llama", "~808 MB", "Small Llama chat model",
            "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            "https://huggingface.co/second-state/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf"
        ),
        ModelOption(
            "Llama 3.1 8B Instruct", "Llama", "~4.92 GB", "Very large download; may exceed phone memory",
            "llama-3.1-8b-instruct-q4_k_m.gguf",
            "https://huggingface.co/cortexso/llama3/resolve/main/llama-3.1-8b-instruct-q4_k_m.gguf"
        )
    )
}
