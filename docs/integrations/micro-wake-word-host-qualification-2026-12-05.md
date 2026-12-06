# Native streaming microWakeWord host qualification

This is a reusable host experiment in `tools/experiments/micro-wake-word`,
not an Android feature, microphone service or provider change. It qualifies
five Apache-2.0 model artifacts from the ESPHome collection (including
trained weights per the upstream NOTICE), at revision
40ff33f57f8fc6ad71a75ef085abbf742495b225:
https://github.com/esphome/micro-wake-word-models/tree/40ff33f57f8fc6ad71a75ef085abbf742495b225/models/v2

Runtime: TensorFlow Lite Micro c30ea54c20a5ca2c0ac5d43280c61ceef78e7fb0;
CPU, fixed 64 KiB arena, 32 resource-variable slots, 13 registered ops,
persistent state over successive input packets. Model files are outside Git
in the Windows AI-Storage drive. All five use 1x3x40 INT8 input, one UINT8
output (scale 1/256). Wake inputs have scale 0.101961; VAD differs
(0.102175); zero-point -128 for all. The source manifest specifies 10 ms
feature steps, thus each three-frame packet advances 30 ms. Do not reuse
the existing MicroSpeech frontend without equivalence evidence.

## Reproduction

Build the pinned TFLM checkout with its default Linux x86_64 GCC makefile
and generated library (e.g. test_micro_speech_test), and obtain the pinned
model collection. The native build helper checks runtime HEAD; the verifier
checks all five model SHA-256 hashes. Use trusted matching library objects.
From the experiment directory:
```sh
./build.sh "$TFLM_ROOT" "$OUTPUT_BINARY"
python verify.py "$OUTPUT_BINARY" "$MODEL_REPO/models/v2"
```
Reference environment: ai-edge-litert 2.3.0, NumPy 2.5.4, Python 3.12;
local host reused the existing scyllasband venv, no new app dependencies.

## Evidence

Ryzen 7 7700, GCC 13.3.0. 240 packets per model (20 constant low,
200 seeded synthetic feature packets, 20 constant low), one persistent
interpreter per stream. Compared every output with desktop LiteRT,
also repeated each stream in a fresh process for deterministic replay,
and verified rejection of a partial packet.

| Model | File bytes | Arena used B | Mean invoke ms | Max parity error (UINT8 LSB) |
|---|---:|---:|---:|---:|
| Alexa | 55856 | 20832 | 0.1029 | 0 |
| Hey Jarvis | 52272 | 20208 | 0.0699 | 0 |
| Hey Mycroft | 57248 | 22128 | 0.0806 | 2 |
| Okay Nabu | 60264 | 23760 | 0.0793 | 1 |
| VAD | 34328 | 12816 | 0.0457 | 1 |

First successful run shown; measurements cover invocation, not capture,
frontend, buffering, Android, power, or detection latency. The input is
synthetic model-domain data, NOT actual speech or calibrated probabilities.
No false-wake or VAD accuracy claim. No trained Aster/Meristem phrase.
A new process starts a fresh model state; no in-place reset claim.

Next: reproduce ESPHome-compatible audio feature extraction and compare
PCM-to-feature outputs, test labeled speech/noise and wake thresholds,
then build a separately gated Android JNI worker and qualify on a physical
device. Device was not attached in this pass. Do not enable persistent
microphone capture automatically. No APK changes or installation.

## PCM streaming frontend and synthesized-speech smoke

Host-only streaming adapter uses pymicro-features 2.0.2, the same frontend
family referenced by microWakeWord training at
4665173cd35f1cff9a61e06fc427f124766c488e. It buffers 160-sample blocks,
preserves frontend state, recovers raw feature values from the package's
1/25.6-scaled output, and reproduces ESPHome's integer quantization
(round raw*256/666 then subtract 128, saturate). Source:
https://github.com/esphome/esphome/blob/884448b9ff45dc98ecaa1ec7c6fd701fb8623f4b/esphome/components/micro_wake_word/micro_wake_word.cpp
The inspected dev source SHA-256 was
c8d8252f2eee7ab310d097563bb1880373ab4ae93d21948218e72a78dd03f28f.
No independent device frontend equivalence claim. Three frames per
model invocation. A discontinuity requires resetting both frontend
and model; the experimental CLI uses a new process per clip.

RED import failure before implementation, GREEN three host unit tests:
fragmented PCM exact packet equality with block-fed package reference,
reset, malformed and oversized input. All 20 PCM cases executed the
actual native models: silence, seeded uniform noise, unrelated eSpeak NG
speech, and a synthesized target phrase, padded with silence.
The following are maxima of the five-output sliding mean (raw UINT8,
not calibrated confidence or actual activation events).

| Model | Silence | Noise | Unrelated | Target | Max output error vs LiteRT (default / no delegates) |
|---|---:|---:|---:|---:|---:|
| Alexa | 1.0 | 1.0 | 1.0 | 255.0 | 12 / 12 |
| Hey Jarvis | 0.0 | 0.0 | 0.0 | 15.4 | 1 / 2 |
| Hey Mycroft | 5.8 | 5.8 | 5.8 | 252.2 | 14 / 14 |
| Okay Nabu | 5.2 | 5.2 | 5.2 | 255.0 | 9 / 1 |
| VAD | 3.8 | 4.8 | 255.0 | 255.0 | 1 / 1 |

The original two-LSB feature-domain gate remains intact in verify.py.
The real-PCM experiment exposed larger drift, so speech_probe.py is
an explicitly diagnostic report, not a passing parity gate. Jarvis
missed this synthetic voice; no tuning or threshold changes. No
human-speaker corpus, noise mixtures, microphone, real-time scheduling,
false alarm rate, Android build, or battery evaluation. VAD is the
stronger immediate candidate, not yet a qualified replacement for Silero.

Reproduce from tools/experiments/micro-wake-word with requirements.txt,
espeak-ng, ffmpeg, pinned model collection and existing native probe:
```sh
python -m unittest -v test_frontend
python speech_probe.py "$OUTPUT_BINARY" "$MODEL_REPO/models/v2"
python speech_probe.py "$OUTPUT_BINARY" "$MODEL_REPO/models/v2" --no-delegates
```
Dependencies were installed in a separate Windows-drive target directory
and loaded via PYTHONPATH, not into Meristem or the existing Python env.
No Android device attached. No APK changes or microphone activation.

## Native PCM frontend and combined inference

The experiment now includes a reusable C++ `micro_audio::FeaturePackets`
component and a single-process PCM-to-model executable. No Python is
required at runtime. The frontend uses the original fixed-point C/C++
implementation from rhasspy/pymicro-features v2.0.2
(96bd69cfad79aa67697e176570d3dd87052c3def, Apache-2.0; upstream includes
KissFFT with its own license). The sources remain external, not vendored.
The build compiles frontend objects with their own include paths to avoid
mixing the two upstream KissFFT versions. The original feature-input
probe remains available unchanged at its CLI boundary.

The frontend owns its initialized state and fixed-size sample/feature
buffers. Feed <=16000 int16 samples per call, single serialized owner,
synchronous packet sink. No audio capture or I/O within the component.
End-of-stream drops incomplete feature packets; a new stream requires
a new frontend and model instance. Frontend allocation occurs during
initialization; no measured no-heap-growth guarantee yet. CLI PCM is
explicit little-endian, 16 kHz mono. Odd-length input is rejected.
Scores are raw UINT8, no wake actions or default thresholds applied.

```sh
./build_frontend.sh "$FRONTEND_ROOT" "$FEATURE_BINARY"
./build.sh "$TFLM_ROOT" "$FEATURE_MODEL_BINARY"
./build.sh "$TFLM_ROOT" "$PCM_MODEL_BINARY" "$FRONTEND_ROOT"
python verify_native_pcm.py "$FEATURE_BINARY" "$FEATURE_MODEL_BINARY" \
  "$MODEL_REPO/models/v2/vad.tflite" "$FRONTEND_ROOT/tests" "$PCM_MODEL_BINARY"
```

Native features matched the Python package byte-for-byte across 462
packets from upstream speech, silence and music WAVs plus seeded noise.
The combined binary reproduced every VAD score from the two-process
reference pipeline. Partial sample rejection and live output before
stdin EOF (50 ms PCM, first score only, not a detection latency)
verified. Existing five-model synthetic tensor parity test still passed.

| Fixture | Packets | Peak raw VAD | Max five-output mean |
|---|---:|---:|---:|
| Noise | 32 | 6 | 3.8 |
| Speech | 99 | 255 | 255 |
| Silence | 32 | 12 | 7.8 |
| Music | 299 | 208 | 197 |

Music exceeds the nominal VAD threshold; do not interpret this model as
a reliable voice-only gate for mixed program audio. Compare against
Silero/MarbleNet and labeled music/speech mixtures before promotion.
A 20-repeat speech-file stream yielded 1999 outputs at 527.4x realtime
offline throughput, including process launch, PCM transfer, frontend
and inference, on Ryzen 7 7700; model invocation mean 0.0376 ms.
This is a single host measurement, not live latency, CPU contention,
battery, or real-time callback qualification.

No Android or OBS build, capture, or consumer deployment. Build revision
checks do not independently authenticate arbitrary prebuilt objects;
use pinned trusted source and freshly built library. The native parity
test checks the VAD model digest before execution.

## Comparative Audio.cpp VAD smoke

Used existing local Audio.cpp release 0.9.3 (41c1f8ff, GCC 13.3,
CPU backend, one requested thread), not a newly built current checkout.
Silero and MarbleNet safetensors from the local upstream checkout
26b8927. SHA-256 respectively
c59271c284ae9c8335d795d60e0bfdb71aaaceec578d9bd9ffc1b8153c319ea1
and b76f67fff9f0955acc7d77fe6de87376b0199100f73cccc41a6d7f41a7ec54ef.
No FireRed or PulseVAD weights found in the checked model store.
No upstream repository changes. Harness:
```sh
python compare_vad.py "$PCM_MODEL_BINARY" "$VAD_MODEL" "$AUDIOCPP_CLI" \
  "$AUDIOCPP_CHECKOUT" "$FRONTEND_ROOT/tests"
```
14 inputs x 3 actual engines. Audio.cpp uses offline default segmentation;
Micro uses causal five-score mean >127.5, mapping scores onto the latest
30 ms of PCM after startup. Durations are union of marked spans,
not accuracy or recall; no time-aligned truth labels. Mixtures use
whole-clip RMS including pauses, joint peak scaling to avoid clipping.
One upstream speech recording and one music excerpt only.

| Fixture | Micro marked s | Silero marked s | MarbleNet marked s |
|---|---:|---:|---:|
| Silence (1 s) | 0 | 0 | 0 |
| Noise (3 s) | 0 | 0 | 0 |
| Speech (3 s) | 1.20 | .956 | .80 |
| Music (9 s) | .72 | 0 | 7.66 |
| Speech + fixed loud noise | 0 | 0 | 0 |
| Speech + fixed music | .12 | 0 | .68 |
| Noise +20 dB | 1.17 | .988 | .84 |
| Noise +10 dB | 1.14 | .956 | .80 |
| Noise 0 dB | .69 | 1.116 | .78 |
| Noise -10 dB | .12 | 1.084 | .80 |
| Music +20 dB | 1.17 | .988 | .80 |
| Music +10 dB | 1.35 | 1.02 | .86 |
| Music 0 dB | 1.05 | 1.116 | .88 |
| Music -10 dB | .84 | 0 | .66 |

Silero rejected this music fixture and retained substantial marked duration
under noise, whereas Micro degraded under noise and both Micro/MarbleNet
marked music. Strong case to retain Silero on mixed program audio; Micro
candidate for microphone-only low-power advisory activity. No production
promotion without labeled corpus, real streaming latency, reset and
false-alarm tests. Fresh CLI process wall times are not comparable to
warm model inference; no speed ratio claim. Audio.cpp reports 129–146 MB
peak RSS including application/backend loading; Micro RSS not measured
in this comparison. Raw report is external on the Windows AI-Storage
drive in wake-probe.Gay4nj/vad-comparison.jsonl. No APK or OBS changes.

## Android JNI bridge (opt-in)

`MicroVadNative` is a Java AutoCloseable in the speech module. Explicit
construction verifies a private copy of the pinned 34,328-byte model,
then loads libmicro_vad_jni.so. No static microphone or model initialization.
Each instance owns its model bytes, fixed 64 KiB tensor arena, recurrent
interpreter and frontend. Serialized feed accepts up to 16000 mono PCM16
samples; output is raw unsigned bytes (use & 255 in Java). Close and
recreate at stream discontinuities. Run off the capture/UI thread.
No decision policy or ASR integration yet. Callers must close the stream.

Pinned NDK 28.2.13676358, API 26. Build PIC archives from the same TFLM
checkout, with separate target architecture labels to avoid reusing host
objects (example for arm64; use x86_64-linux-android26-clang[++] and
TARGET_ARCH=android_x86_64 for x86_64):
```sh
ndk="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
cd "$TFLM_ROOT"
make -f tensorflow/lite/micro/tools/make/Makefile -j4 \
  TARGET_ARCH=android_arm64 CXX="$ndk/aarch64-linux-android26-clang++" \
  CC="$ndk/aarch64-linux-android26-clang" AR="$ndk/llvm-ar" \
  ADDITIONAL_DEFINES='-fPIC -Wno-error -DKERNELS_OPTIMIZED_FOR_SPEED' microlite
# Host JNI reference archive:
make -f tensorflow/lite/micro/tools/make/Makefile -j3 TARGET_ARCH=host_pic \
  ADDITIONAL_DEFINES='-fPIC -DKERNELS_OPTIMIZED_FOR_SPEED' microlite
```
From the experiment directory, build each ABI using:
```sh
./build_jni.sh "$TFLM_ROOT" "$FRONTEND_ROOT" "$ARM64_ARCHIVE" \
  "$JNI_ROOT/arm64-v8a/libmicro_vad_jni.so" arm64-v8a
./build_jni.sh "$TFLM_ROOT" "$FRONTEND_ROOT" "$X86_ARCHIVE" \
  "$JNI_ROOT/x86_64/libmicro_vad_jni.so" x86_64
./build_jni.sh "$TFLM_ROOT" "$FRONTEND_ROOT" "$HOST_ARCHIVE" \
  "$HOST_JNI/libmicro_vad_jni.so" host
```
Use trusted matching archives. Both Android libraries link with hidden
internal symbols, shared libc++ from the existing application, and no
second shared LiteRT runtime. All load segments have 16 KiB alignment.
Unstripped library sizes about 404 KiB ARM64 and 393 KiB x86_64.

Gradle opt-in `-PmicroVadJniDir="$JNI_ROOT"` requires both ABI files.
Use a dedicated directory containing only the intended JNI libraries.
Verified `:speech:mergeDebugJniLibFolders` with byte-identical output
for both ABIs; rerun without property removes both from merged output.
Existing Gradle srcDir API emits a deprecation warning, no build error.
No final APK assembled, installed or tested. The phone was disconnected.

Host Java 17-target compilation and OpenJDK 21 -Xcheck:jni execution of
JniParity.java passed: all 99 actual speech scores matched the standalone
native reference for fragmented 257-sample and 16000-sample chunks in
independent model instances. Empty/oversized input, closed handle and
wrong weight hash checked. This is a real desktop JNI run, not Android
runtime parity, energy or microphone qualification. No production
provider/default changes. Next use physical-device instrumentation with
the same pinned model and fixtures before enabling a microphone session.

## Physical Pixel 10 Pro acceptance

User connected the phone. Android 17, arm64-v8a, 4096-byte current
system page size. Standalone ART app_process test via adb under a
uniquely allocated /data/local/tmp directory; no APK install, no
Meristem app-data access, no microphone or permission changes.
The same ARM64 JNI library from 1ea75e7b7 and pinned VAD weights were
used; device and host SHA-256 checked. D8 from Android build-tools
36.0.0 converted the Java 17 classes with --min-api 26.

JniParity passed 99/99 reference outputs in both independent streams
(fragmented and one-second chunks), empty/oversized input, close and
model hash rejection. Actual ART execution, not an emulator or host run.

JniSustained.java ran 1,000 consecutive 300 ms calls after three seconds
of warmup, feeding repeated copies of the same speech fixture. Results:
10,000 outputs, 300 s input in 0.274 s wall time (1094.5x offline
real time); p50 0.2411 ms, p95 0.4769 ms, max 1.3001 ms per 300 ms
feed, including Java/JNI input/output and frontend/inference. Initial
construction 13.471 ms. Fifty close/recreate cycles passed. Whole
ART process VmHWM and VmRSS both 137180 kB at the reported sampling
point, not isolated model memory or a no-leak proof. Device temp files
removed after verification; no persistent installed-app change.

This is an unpaced short-duration CPU throughput test, not sustained
five-minute wall-clock use, microphone latency, power or thermal
measurement. No final APK, UI/provider integration, or production
capture qualification. Next: integrate explicit local voice-session
lifecycle and evaluate real-time resource consumption on the phone.

## Parakeet voice-session integration

Added optional microVadModelPath to ParakeetMediaPipe provider settings
(default blank/off). In Settings > Speech, its configuration imports only
the verified v2 VAD weights through a bounded size and SHA-256 check;
the file stays in the app's models/micro-vad directory. Disable clears
the provider selection without deleting the imported model.
Use an APK built with -PmicroVadJniDir pointing to the previously
qualified JNI libraries. No network or background capture is introduced.

The existing 16 kHz AudioRecord stream now sends exact short PCM blocks
through its bounded queue. Parakeet's worker optionally observes the
same blocks with a per-session MicroVadMonitor before converting them
to float for unconditional transcription. No VAD gating, endpoint
detection, new microphone, ASR replacement or cloud fallback.
The monitor averages the most recent five unsigned scores (available
scores during startup); the recording button displays VAD score/255
or unavailable. Scores are advisory, not calibrated probability.
Missing, invalid, or unavailable detector disables monitoring rather
than aborting ASR. The native monitor is closed in the worker finally
block. A new recording gets new frontend/recurrent state.
This uses the existing ASR worker, not an independent real-time lane;
observations may lag if transcription itself falls behind.

RED: new monitor tests failed to compile before implementation.
GREEN: speech debug unit suite 160 tests reported, 157 passed, 3
existing skips, zero errors/failures. Includes bounded invalid-model
import, unsigned rolling scores, detector failure/close, provider
serialization/default off. App compileDebugKotlin with both native ABI
libraries opted in passed. No full app test suite or APK assembly.

Physical Pixel 10 Pro: MonitorParity.java ran the actual compiled
Kotlin monitor, Java bridge and ARM64 JNI through ART app_process.
All ten smoothed 300 ms observations matched the 99-score native
reference; no warning; close behavior verified. D8 used the matching
Kotlin stdlib 2.4.0 and the classes from speech compileDebugKotlin.
Temporary test files removed. This tests the monitor path, not the
whole interactive Parakeet capture session. Existing app not modified.
Next gate: build/sign compatible APK, install -r only after preserving
app data, exercise actual dictation and model import, then compare
paced capture power/latency with monitoring enabled and disabled.

## APK upgrade and native dependency correction

The first full APK build exposed an important packaging issue: neither
the installed APK nor the newly assembled APK contained libc++_shared.so,
while the original standalone Micro VAD JNI library required it.
Installation was withheld. Android build_jni.sh now links the C++ runtime
statically with hidden archive symbols; host builds are unchanged.
Both Android ABIs rebuilt, with only libc, libm and libdl dependencies
and 16 KiB load alignment. Actual Pixel MonitorParity passed all ten
observations again without supplying a separate libc++ runtime.

The corrected :app:assembleDebug with microVadJniDir pointing to the
static-android output succeeded. ARM64 APK contains exactly one VAD
library (513832 bytes stripped), one libLiteRt.so, no shared C++ runtime
dependency for VAD. Existing duplicate libomp packaging warnings remain.
Old APK preserved externally; signer SHA-256 matched the new APK.
Before upgrade, the established debug backup script produced a 7.7 MiB
0600 archive under /var/tmp/rikkahub-local-backups; all 146 manifest
file hashes verified, including database and DataStore. This selective
backup excludes model weights and caches; no app data was cleared.
adb install -r succeeded. Installed APK SHA-256:
e39c42547059254142284e5c513060e6962e7552e775637a3510bd18ef1eefe9
Package excp.rikkahub.local.debug 2.4.1 (171). Database and DataStore
present after upgrade; process running with RouteActivity resumed.
No AndroidRuntime error returned in the checked recent log window.
Previous APK and rebuilt APK stored in the external Windows AI-Storage
wake-probe.Gay4nj/jni/apk directory.

Verified VAD model staged at Download/meristem-micro-vad-v2.tflite on
the phone for explicit import via Parakeet settings. No provider selection
or microphone permissions changed. No Parakeet .litertlm model found
in the app models directory or the checked external model stores.
Actual interactive dictation and energy comparison therefore remain
unverified; use the existing verified Parakeet download (614.6 MB)
and import the staged VAD model, then test with real speech.

## Installed-app Parakeet + Micro VAD replay acceptance

2026-12-06: retrieved the exact pinned Parakeet LiteRT-LM artifact
(614588752 bytes, SHA-256 66c5a74cf6c2c1d2b990901f6cece5bb53e3214dbceafa0989900a6f0eeb3504)
onto the external Windows AI-Storage drive, verified before and after
copying into the debug app's existing models/mediapipe-parakeet directory.
The pinned 34328-byte VAD file was also staged in models/micro-vad and
its SHA-256 checked. Existing files were not overwritten; no saved
provider selection, permissions or database changes were requested.
Temporary staging files were removed.

New ParakeetMicroVadDeviceTest built using :app:assembleDebugAndroidTest
with the statically linked Micro VAD JNI directory. Updated only the
debug test APK in place. Instrumentation explicitly replayed a 186326-byte
16 kHz PCM16 synthetic speech fixture (eSpeak NG, 5.823 s), with identical
3200-sample blocks in two fresh real MediaPipe AudioTranscriber instances.
Used actual installed app JNI and the production transcript accumulator,
not the controller's microphone/coroutine path. Fixture was removed
after the test. Test passed OK (1 test) in 8.994 s.

- VAD disabled: 2260.812 ms replay including finishStream.
- VAD enabled: 2803.265 ms replay, 10.205 ms spent in VAD JNI calls,
  193 scores, peak 255.
- Both final transcripts exactly: "This is a test of local speech
  recognition. Hello from Mariston." Expected spoken final word was
  "Meristem"; this recognition error existed in both conditions.
- Approximate direct VAD overhead: 0.18% of input duration, not a
  battery measurement. End-to-end timing differs across just two
  unpaced runs; do not attribute the full wall-time difference to VAD.

Reproduce fixture using:
```sh
espeak-ng -v en-us -s 145 --stdout 'This is a test of local speech recognition. Hello from Meristem.' |
  ffmpeg -hide_banner -loglevel error -i pipe:0 -af apad=pad_dur=1 -ar 16000 -ac 1 -f s16le test.pcm
```
Pass a readable staged PCM path using instrumentation argument
parakeetFixture and class
me.rerere.rikkahub.data.ai.ParakeetMicroVadDeviceTest. Test requires the
two explicitly installed model files, and skips without a fixture.

Phone has 6.6 GiB free after model installation. App relaunched with
existing database present. No interactive speech recording, UI import,
continuous microphone service, energy test, full regression suite or
release/push performed.
