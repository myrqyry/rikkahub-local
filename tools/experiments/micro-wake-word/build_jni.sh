#!/usr/bin/env bash
set -euo pipefail
[[ $# == 5 ]] || { echo "Usage: $0 TFLM_ROOT FRONTEND_ROOT PIC_ARCHIVE OUTPUT host|arm64-v8a|x86_64" >&2; exit 2; }
src="$(cd "$(dirname "$0")" && pwd)"
tflm="$(realpath "$1")"; front="$(realpath "$2")"; archive="$(realpath "$3")"; output="$(realpath -m "$4")"
[[ "$(git -C "$tflm" rev-parse HEAD)" == c30ea54c20a5ca2c0ac5d43280c61ceef78e7fb0 ]]
[[ "$(git -C "$front" rev-parse HEAD)" == 96bd69cfad79aa67697e176570d3dd87052c3def ]]
jni=()
stl=()
case "$5" in
 host) cxx=g++; jdk="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"; jni=(-I"$jdk/include" -I"$jdk/include/linux");;
 arm64-v8a|x86_64)
  ndk="${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME to NDK 28.2.13676358}"
  # The application does not package libc++_shared.so. Keep our C++ ABI private.
  stl=(-static-libstdc++)
  triple=aarch64; [[ "$5" == arm64-v8a ]] || triple=x86_64
  cxx="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/$triple-linux-android26-clang++";;
 *) exit 2;;
esac
mkdir -p "$(dirname "$output")"
work="$(mktemp -d "${TMPDIR:-/tmp}/mww-jni-objects.XXXXXX")"
trap 'rm -f -- "$work"/*.o; rmdir -- "$work"' EXIT
f="$front/tensorflow/lite/experimental/microfrontend/lib"
sources=("$f/"{kiss_fft_int16,fft,fft_util,filterbank,filterbank_util,frontend,frontend_util,log_lut,log_scale,log_scale_util,noise_reduction,noise_reduction_util,pcan_gain_control,pcan_gain_control_util,window,window_util}.cc "$front/kissfft/kiss_fft.cc" "$front/kissfft/tools/kiss_fftr.cc")
objects=()
for source in "${sources[@]}"; do
 obj="$work/$(basename "$source").o"
 "$cxx" -std=c++17 -O2 -fPIC -fvisibility=hidden -DFIXED_POINT=16 -I"$front" -I"$front/kissfft" -c "$source" -o "$obj"
 objects+=("$obj")
done
d="$tflm/tensorflow/lite/micro/tools/make/downloads"
"$cxx" -std=c++17 -O2 -fPIC -fvisibility=hidden -fno-rtti -fno-exceptions -fno-threadsafe-statics -DTFLM_REMOVE_VIRTUAL_DELETE -DTF_LITE_DISABLE_X86_NEON -DFLATBUFFERS_LOCALE_INDEPENDENT=0 -DFLATBUFFERS_PREFER_PRINTF=1 -DKERNELS_OPTIMIZED_FOR_SPEED -DTF_LITE_USE_CTIME -I"$tflm" -I"$d" -I"$d/flatbuffers/include" -I"$d/kissfft" -I"$front" "${jni[@]}" "${stl[@]}" -shared "$src/micro_vad_jni.cpp" "${objects[@]}" "$archive" -Wl,--exclude-libs,ALL -Wl,--no-undefined -lm -o "$output"
