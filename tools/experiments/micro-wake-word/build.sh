#!/usr/bin/env bash
set -euo pipefail
[[ $# == 2 || $# == 3 ]] || { echo "Usage: $0 TFLM_ROOT OUTPUT [FRONTEND_ROOT]" >&2; exit 2; }
src="$(cd "$(dirname "$0")" && pwd)/probe.cpp"
output="$(realpath -m "$2")"
extra=()
if [[ $# == 3 ]]; then
  front="$(realpath "$3")"
  [[ "$(git -C "$front" rev-parse HEAD)" == 96bd69cfad79aa67697e176570d3dd87052c3def ]] || exit 2
  f="$front/tensorflow/lite/experimental/microfrontend/lib"
  work="$(mktemp -d "$(dirname "$output")/mww-objects.XXXXXX")"
  trap 'rm -f -- "$work"/*.o; rmdir -- "$work"' EXIT
  sources=("$f/"{kiss_fft_int16,fft,fft_util,filterbank,filterbank_util,frontend,frontend_util,log_lut,log_scale,log_scale_util,noise_reduction,noise_reduction_util,pcan_gain_control,pcan_gain_control_util,window,window_util}.cc "$front/kissfft/kiss_fft.cc" "$front/kissfft/tools/kiss_fftr.cc")
  objects=()
  for source in "${sources[@]}"; do
    obj="$work/$(basename "$source").o"
    g++ -std=c++17 -O2 -DFIXED_POINT=16 -I"$front" -I"$front/kissfft" -c "$source" -o "$obj"
    objects+=("$obj")
  done
  extra=(-DMWW_PCM_FRONTEND -I"$front" "${objects[@]}")
fi
cd "$1"
[[ "$(git rev-parse HEAD)" == c30ea54c20a5ca2c0ac5d43280c61ceef78e7fb0 ]] || exit 2
gen=gen/linux_x86_64_default_gcc
d=tensorflow/lite/micro/tools/make/downloads
g++ -std=c++17 -Os -fno-rtti -fno-exceptions -fno-threadsafe-statics -ffunction-sections -fdata-sections -DTFLM_REMOVE_VIRTUAL_DELETE -DTF_LITE_DISABLE_X86_NEON -DFLATBUFFERS_LOCALE_INDEPENDENT=0 -DFLATBUFFERS_PREFER_PRINTF=1 -DKERNELS_OPTIMIZED_FOR_SPEED -DTF_LITE_USE_CTIME -I. -I"$d" -I"$d/flatbuffers/include" -I"$d/kissfft" -I"$gen/genfiles" "$src" "${extra[@]}" "$gen/lib/libtensorflow-microlite.a" -Wl,--gc-sections -lm -o "$output"
