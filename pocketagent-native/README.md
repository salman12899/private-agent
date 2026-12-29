# PocketAgent Native (Kotlin)

This is a separate, standalone native Android app under `pocketagent-native/`. It does not depend on Flutter and does not replace the original PrivateAgent app.

## Current foundation

- Native Kotlin Android launcher and simple chat interface.
- Local chat history stored on-device with SharedPreferences.
- Explicit user-triggered screen text reading through Android Accessibility.
- No Telegram integration.
- No cloud AI provider or AI API key.
- No automatic background screen monitoring or automatic UI actions.

## Not implemented yet

The Qwen3-0.6B GGUF inference runtime and model download/management are not connected in this initial foundation. The chat UI states this clearly; it does not pretend to generate model responses.

## Build

Open this directory as an Android Gradle project, or from a machine with Android SDK and Gradle installed:

```sh
cd pocketagent-native
gradle --no-daemon :app:assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

Enable screen reading only when needed from the app's **Enable screen access** button and Android Accessibility settings. The service reads the current accessibility tree only after you tap **Read current screen** in the app.
