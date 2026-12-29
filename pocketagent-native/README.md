# PocketAgent Native (Kotlin)

Native Android app for running downloaded GGUF language models locally.

## Features

- Native chat interface with saved conversation history.
- On-device inference through the CPU build of llama.cpp (arm64-v8a).
- GGUF model downloads for Qwen and Llama, plus custom HTTPS model links.
- Model files stay separate from the APK in the app's private model folder.
- Manual LAN status server on port 8080 with a generated bearer token.
- Explicit, user-enabled accessibility screen reader foundation.

## Offline AI chat

Download a compatible GGUF model, select it in **AI model library**, then return to Chat and send a message. The model is loaded on the phone and generates the answer locally. After the model has been downloaded, inference does not require an API key or an internet connection. Chat history is stored locally and supplied as context for subsequent messages.

The current native integration targets arm64-v8a and uses CPU inference. Start with a small quantized model such as Qwen3 0.6B Q4_K_M. Larger models require substantially more memory and may fail to load on a phone. The app limits generation to 256 tokens per reply and uses a 4096-token context.

The LAN status server is still a separate status/API scaffold; its chat endpoint is not yet connected to the local inference engine.

## Build

Requirements: Android SDK, Android NDK, CMake 3.22.1, Git, and a working Gradle installation. The first native build fetches the pinned llama.cpp source tag from GitHub, so the first build needs internet access. Subsequent model inference itself is offline.

```sh
cd pocketagent-native
gradle --no-daemon --max-workers=1 :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

Install on an arm64 Android device:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell monkey -p dev.pocketagent.nativeapp 1
```

This integration has been added to the source branch but still needs a successful native build and physical-device test. Review build output before installing.
