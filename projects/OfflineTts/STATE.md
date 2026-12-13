# OfflineTts - STATE

## Stage 1 (this ZIP)
- Android Studio project, Java, minSdk 19 (Android 4.4.4), no external dependencies. Not compiled or run yet.
- UI: text box, open .txt (UTF-8 / windows-1255), read / pause / from start, speed, language (he/en), speech settings.
- SentenceSplitter: splits text into sentences (max ~180 chars per chunk).
- ReaderEngine: common interface. SystemTtsEngine = phone's installed speech engine (works today).
- NeuralEngine + Synthesizer: ready pipeline for a neural model (synthesize ahead on one thread, play on another,
  max 2 sentences buffered, AudioTrack streaming). Only the Synthesizer implementation is missing.

## Stage 2 (not built)
- Implement `Synthesizer` with a neural model that runs on API 19 / 512MB RAM, then in MainActivity.onCreate replace
  `new SystemTtsEngine(...)` with `new NeuralEngine(new <YourSynthesizer>(...))`.
- Blockers to resolve first: native inference library built for API 19 (prebuilt ONNX Runtime needs API 21+),
  Hebrew phonemization front-end, measuring speed + RAM on the real device.
