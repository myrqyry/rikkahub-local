#!/usr/bin/env bash
set -euo pipefail
[[ $# == 2 ]] || { echo "Usage: $0 TFLM_ROOT OUTPUT" >&2; exit 2; }
src="$(cd "$(dirname "$0")" && pwd)/probe.cpp"
output="$(realpath -m "$2")"
cd "$1"
[[ "$(git rev-parse HEAD)" == c30ea54c20a5ca2c0ac5d43280c61ceef78e7fb0 ]] || exit 2
gen=gen/linux_x86_64_default_gcc
d=tensorflow/lite/micro/tools/make/downloads
g++ -std=c++17 -Os -fno-rtti -fno-exceptions -fno-threadsafe-statics -ffunction-sections -fdata-sections -DTFLM_REMOVE_VIRTUAL_DELETE -DTF_LITE_DISABLE_X86_NEON -DFLATBUFFERS_LOCALE_INDEPENDENT=0 -DFLATBUFFERS_PREFER_PRINTF=1 -DKERNELS_OPTIMIZED_FOR_SPEED -DTF_LITE_USE_CTIME -I. -I"$d" -I"$d/flatbuffers/include" -I"$d/kissfft" -I"$gen/genfiles" "$src" "$gen/lib/libtensorflow-microlite.a" -Wl,--gc-sections -lm -o "$output"
