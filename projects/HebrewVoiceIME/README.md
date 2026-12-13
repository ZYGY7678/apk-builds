# HebrewVoiceIME – offline Hebrew voice typing keyboard

Model: ivrit-ai zipformer2-66m-streaming-he (int8, sherpa-onnx) · Java · minSdk 19 · armeabi-v7a

## Steps
1. `tools/get_model.sh`  (needs access to huggingface.co) → files land in app/src/main/assets/model/
   (or push them to /sdcard/zipformer-he/ on the phone instead).
2. Native libs: app/src/main/jniLibs/armeabi-v7a already holds the official sherpa-onnx v2.0.1 libs
   (built for API 21+, fine for testing on newer phones).
   For Android 4.4 run `tools/build_api19.sh` (NDK r25c) and see the note at its end.
3. Build: `gradle assembleDebug`  (AGP 7.4.2 / JDK 11).  Sign with v1 (jarsigner) for 4.4.
4. Install, open the app → "בדיקת טעינת המודל" → enable + select the keyboard → tap 🎤 in any text field.

## Files
- SpeechIME.java – keyboard: mic toggle, partial text as composing text, commit on endpoint
- Asr.java / ModelStore.java – recognizer config and model lookup
- com/k2fsa/sherpa/onnx – official sherpa-onnx Java API (Apache-2.0), LibraryUtils replaced for Android

License credit: model CC-BY-4.0 (Yakov Kolani / ivrit.ai).