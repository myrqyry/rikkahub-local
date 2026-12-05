#!/usr/bin/env bash
# Build the optional, self-contained Android decoder. No sibling checkout required.
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
src="$root/app/src/main/rust/symphonia-audio"
ndk="${1:?Usage: build_symphonia_audio.sh /path/to/android-ndk}"
bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
target="${CARGO_TARGET_DIR:-$src/target}"
out="${2:-$root/app/build/generated/symphoniaAudio/jniLibs}"
for entry in "aarch64-linux-android:arm64-v8a" "x86_64-linux-android:x86_64"; do
    triple="${entry%%:*}"
    abi="${entry##*:}"
    linker="$bin/${triple}26-clang"
    linker_var="CARGO_TARGET_${triple^^}_LINKER"
    linker_var="${linker_var//-/_}"
    env "$linker_var=$linker" CARGO_TARGET_DIR="$target" cargo build --locked --release --lib --target "$triple" --manifest-path "$src/Cargo.toml"
    libs="$target/$triple/release"
    mkdir -p "$out/$abi"
    "$linker" -shared -fPIC -O2 -Wall -Wextra -Werror "$src/jni.c" -L"$libs" -lsymphonia_probe -Wl,-z,defs -Wl,-soname,libsymphonia_jni.so -o "$out/$abi/libsymphonia_jni.so"
    cp "$libs/libsymphonia_probe.so" "$out/$abi/libsymphonia_probe.so"
done
