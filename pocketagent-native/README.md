# PocketAgent Native (Kotlin)

Native Android app for local, offline text generation.

## On-device AI runtime

PocketAgent now uses Google's LiteRT-LM Android runtime, not llama.cpp. The supported phone model is the official Qwen3 0.6B dynamic INT4 .litertlm artifact from litert-community/Qwen3-0.6B.

- Model file: Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm
- Approximate download: 329 MB
- Runtime: LiteRT-LM 0.19.0 or newer
- Backend: CPU for broad Android compatibility
- Model weights are stored separately from the APK.
- After the model is downloaded and loaded, chat inference is on-device and offline.

GGUF files are not supported by this LiteRT-LM build. Import a .litertlm file only.

## Build

Requirements: JDK 17, Android SDK, Gradle 8.13+, Android Gradle Plugin 8.13.2, Kotlin 2.3.0. The first build downloads LiteRT-LM dependencies from Google Maven.

```sh
cd pocketagent-native
gradle --no-daemon --max-workers=1 :app:assembleDebug
```

APK output: app/build/outputs/apk/debug/app-debug.apk.

Install:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell monkey -p dev.pocketagent.nativeapp 1
```

The source update must be built and tested on a physical arm64 Android device before it can be considered verified.