#include <jni.h>
#include <android/log.h>
#include "llama.h"
#include <algorithm>
#include <mutex>
#include <string>
#include <thread>
#include <codecvt>
#include <locale>
#include <vector>

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "PocketAgent", __VA_ARGS__)

static llama_model * g_model = nullptr;
static std::mutex g_mutex;

static jstring toJavaString(JNIEnv * env, const std::string & value) {
    try {
        std::wstring_convert<std::codecvt_utf8_utf16<char16_t>, char16_t> converter;
        std::u16string utf16 = converter.from_bytes(value);
        return env->NewString(reinterpret_cast<const jchar *>(utf16.data()), (jsize)utf16.size());
    } catch (...) {
        return env->NewStringUTF("ERROR: The model returned text with an invalid character sequence.");
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_dev_pocketagent_nativeapp_LocalInference_nativeLoad(JNIEnv * env, jobject, jstring jpath) {
    const char * path = env->GetStringUTFChars(jpath, nullptr);
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_model) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    llama_backend_init();
    llama_model_params params = llama_model_default_params();
    params.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path, params);
    env->ReleaseStringUTFChars(jpath, path);
    if (!g_model) return env->NewStringUTF("Could not load this GGUF model. Check that the file is complete and supported, and that the phone has enough free memory.");
    return env->NewStringUTF("");
}

extern "C" JNIEXPORT jstring JNICALL
Java_dev_pocketagent_nativeapp_LocalInference_nativeGenerate(JNIEnv * env, jobject, jstring jprompt, jint max_tokens) {
    const char * prompt_chars = env->GetStringUTFChars(jprompt, nullptr);
    std::string user_prompt(prompt_chars ? prompt_chars : "");
    env->ReleaseStringUTFChars(jprompt, prompt_chars);

    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model) return env->NewStringUTF("ERROR: No model is loaded. Select a downloaded GGUF model first.");

    const char * tmpl = llama_model_chat_template(g_model);
    llama_chat_message message = {"user", user_prompt.c_str()};
    std::vector<char> formatted(std::max<size_t>(4096, user_prompt.size() * 3 + 1024));
    int32_t formatted_len = llama_chat_apply_template(tmpl, &message, 1, true, formatted.data(), (int32_t) formatted.size());
    if (formatted_len < 0) return env->NewStringUTF("ERROR: This model's chat template could not be applied.");
    if ((size_t)formatted_len >= formatted.size()) {
        formatted.resize((size_t)formatted_len + 1);
        formatted_len = llama_chat_apply_template(tmpl, &message, 1, true, formatted.data(), (int32_t) formatted.size());
    }
    if (formatted_len < 0) return env->NewStringUTF("ERROR: Failed to format the prompt.");

    std::string prompt(formatted.data(), (size_t)formatted_len);
    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    int32_t needed = -llama_tokenize(vocab, prompt.c_str(), (int32_t)prompt.size(), nullptr, 0, true, true);
    if (needed <= 0 || needed > 3500) return env->NewStringUTF("ERROR: The conversation is too long for this phone's current context. Start a new chat and try again.");

    std::vector<llama_token> tokens((size_t)needed);
    if (llama_tokenize(vocab, prompt.c_str(), (int32_t)prompt.size(), tokens.data(), needed, true, true) < 0)
        return env->NewStringUTF("ERROR: Could not tokenize the prompt.");

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = 4096;
    cparams.n_batch = 2048;
    cparams.n_threads = std::max(2, (int)std::thread::hardware_concurrency() - 2);
    cparams.n_threads_batch = cparams.n_threads;
    llama_context * ctx = llama_init_from_model(g_model, cparams);
    if (!ctx) return env->NewStringUTF("ERROR: Could not create an inference context. The model may be too large for available memory.");

    llama_sampler * sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.9f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    llama_batch batch = llama_batch_get_one(tokens.data(), (int32_t)tokens.size());
    std::string output;
    const int limit = std::max(16, std::min((int)max_tokens, 512));
    bool failed = false;
    for (int i = 0; i < limit; ++i) {
        if (llama_decode(ctx, batch) != 0) { failed = true; break; }
        llama_token token = llama_sampler_sample(sampler, ctx, -1);
        if (llama_vocab_is_eog(vocab, token)) break;
        char piece[512];
        int n = llama_token_to_piece(vocab, token, piece, sizeof(piece), 0, true);
        if (n < 0) continue;
        output.append(piece, (size_t)n);
        batch = llama_batch_get_one(&token, 1);
    }

    llama_sampler_free(sampler);
    llama_free(ctx);
    if (failed) return env->NewStringUTF("ERROR: Model decoding failed. Try reselecting the model or using a smaller model.");
    if (output.empty()) return env->NewStringUTF("ERROR: The model returned no text. Try another GGUF model.");
    return toJavaString(env, output);
}
