#!/usr/bin/env bash
set -euo pipefail
[[ $# == 2 ]] || { echo "Usage: $0 FRONTEND_ROOT OUTPUT" >&2; exit 2; }
src="$(cd "$(dirname "$0")" && pwd)/native_pcm_features.cpp"
output="$(realpath -m "$2")"
cd "$1"
[[ "$(git rev-parse HEAD)" == 96bd69cfad79aa67697e176570d3dd87052c3def ]] || exit 2
f=tensorflow/lite/experimental/microfrontend/lib
sources=("$f/"{kiss_fft_int16,fft,fft_util,filterbank,filterbank_util,frontend,frontend_util,log_lut,log_scale,log_scale_util,noise_reduction,noise_reduction_util,pcan_gain_control,pcan_gain_control_util,window,window_util}.cc)
g++ -std=c++17 -O2 -DFIXED_POINT=16 -I. -Ikissfft "$src" "${sources[@]}" kissfft/kiss_fft.cc kissfft/tools/kiss_fftr.cc -o "$output"
