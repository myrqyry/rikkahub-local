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
