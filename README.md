# Riam AI

Offline chat with your own GGUF model (llama.cpp v1.0.0, CPU).

## Build and run
1. Install Android Studio. In SDK Manager add Android 35, NDK (Side by side) 27.0.12077973 and CMake 3.22.1.
2. Open the `RiamAI` folder and let Gradle sync. Use JDK 17 or 21. The first build needs internet (downloads llama.cpp) and takes several minutes.
3. Connect an arm64 phone (Android 9+) with USB debugging and press Run.
4. APK: Build > Build APK(s). Command line: run `gradle wrapper` once (the wrapper jar is not included), then `./gradlew assembleDebug`.

## Models
Start with a small instruct model (0.5B–3B, Q4_K_M, about 0.4–2 GB). The file is copied into app storage, so keep that much space free.

## Notes
- System prompt: `app/src/main/res/values/strings.xml`
- Context 2048 tokens, replies up to 512; oldest turns are dropped when full.
- Templates llama.cpp does not recognise fall back to ChatML.
- The menu icon on Home opens Select Model.
