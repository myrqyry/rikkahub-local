# Supertonic 3 — optional local TTS

Supertonic 3 INT8 uses the pinned Sherpa-ONNX v2.0.4 Android JNI
runtime. It runs offline on CPU (four threads), not on the mobile
NPU or GPU. It offers ten speaker presets, explicit language or
automatic language selection, speed, denoising steps and random or
fixed seed. The normal TTS controller receives 44.1 kHz mono PCM16.
A session reuses its model; cancellation invalidates its output and
the native callback can stop at chunk boundaries, not necessarily
during an individual model step.

## Build and model installation

1. Download the [official static-link Android release](https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-v2.0.4-android-static-link-onnxruntime.tar.bz2).
   Its SHA256 is `f2959b88ede92654116c19da10b0acc25022bbe399c289c257e080be3b15d77b`.
   Extract and stage only the arm64-v8a and x86_64 directories, each
   containing only libsherpa-onnx-jni.so. The build verifies their
   exact hashes. Do not include a second shared libonnxruntime.so.
2. Build with `./gradlew :app:assembleDebug -PsupertonicJniDir=/absolute/path/to/staged/jniLibs`.
   Without this opt-in, no Sherpa JNI runtime is packaged, and the
   provider is not offered when adding a new voice.
3. Download the [official INT8 model bundle](https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2).
   SHA256 `82fa96f91c4ef8abaae3a14a3f4153facf88bed821d1f7331cec2700f432c427`.
   Extract the archive. In Settings → Speech, add Supertonic 3
   (Local CPU), import the extracted folder, select a voice and
   save the provider. The seven required files are verified by size
   and SHA256 before native loading. Imports stage a separate folder
   so a failed import cannot overwrite a previous working model.

The Kotlin JNI API is unchanged from the v2.0.4
[upstream Tts.kt](https://github.com/k2-fsa/sherpa-onnx/blob/v2.0.4/sherpa-onnx/kotlin-api/Tts.kt).
Sherpa, ONNX Runtime and Supertonic license notices are included in
the speech assets. No weights or native binaries are checked into
this repository. Existing providers, the existing shared ORT
1.25.0 and selected defaults remain unchanged. Missing runtime or
model fails explicitly at this provider boundary.

## Device verification

On a Pixel 10 Pro with the official INT8 bundle, the native CPU
probe loaded in 0.995 s and generated three short utterances in
0.706–0.860 s (audio 1.834–2.721 s). Offline ASR recognized two
sentences exactly; the name Meristem was transcribed as Maristim.

The isolated Android instrumentation APK exercised the actual
TTSManager, registered provider, static Sherpa JNI, and model.
Two seeded English generations were byte-identical, selecting the
tenth speaker changed the waveform, and Spanish generated valid
44.1 kHz PCM. Both English speaker outputs transcribed exactly.
The app's shared ONNX Runtime 1.25.0 performed a real identity model
inference before and after the Sherpa session in the same process.
The full speech JVM suite passed 161 tests (3 opt-in skips); app
Kotlin compilation succeeded. A subsequent ARM64 app build retained
all 38 existing native libraries byte-for-byte and added only Sherpa JNI.
The signed debug upgrade and seven-file model installation were verified
on the Pixel. The installed app's own opt-in instrumentation test
generated 120016 PCM samples at 44100 Hz in 2205 ms, including initial
model verification and loading. Existing provider selection was not
changed. Physical audio playback, full settings UI interaction,
Spanish intelligibility, other languages, thermal endurance,
16 KB page devices, x86_64 runtime and mobile acceleration still
require qualification.
