# Optional local audio decode for Meristem

Source snapshot of the user-owned Droplette experiment at
`a17e73b6`, `rust/audio-decode-probe`: the same packet decoder and JNI
ownership contract, pinned to Symphonia 0.6.1 (MPL-2.0), with only native
FLAC/MP3/Ogg Vorbis and ID3 metadata features enabled. JNI class names and the
16-million-sample limit are specific to Meristem. This snapshot has no
sibling-checkout or runtime network dependency.

Symphonia upstream source: https://github.com/pdeljanov/Symphonia/tree/v0.6.1
and the exact crates in Cargo.lock (https://crates.io). The accompanying
MPL-2.0 license is retained. Review all transitive crate notices and
source-distribution requirements before publicly distributing an APK.

## Linux developer build (experimental, off by default)

Install Rust >= 1.85 with aarch64-linux-android and x86_64-linux-android
targets and Android NDK (validated with 28.2.13676358). From repository root:

    rustup target add aarch64-linux-android x86_64-linux-android
    ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest -PsymphoniaAudio=true -PsymphoniaNdk="$HOME/Android/Sdk/ndk/28.2.13676358"

Gradle builds the two locked Rust libraries and JNI adapters before native
library merging. No Rust build or library is required by ordinary APKs.
Use the same opt-in flag when building the test APK. A missing native
library disables compressed format advertisement, rather than falling
back to a cloud or other decoder. Build script targets the Linux host.

The SAF importer accepts MP3, FLAC and Ogg Vorbis when the native library is available
and the selected EmbeddingGemma 2 bundle supports audio. Existing WAV
validation and normalization remain authoritative. The shared resampler
accepts only mono/stereo finite PCM at 8–96 kHz and produces 16 kHz mono
PCM16 WAV. Compressed inputs are capped at 64 MiB, 16 million interleaved
decoded samples, and 300 seconds (the earliest cap wins). This is not a
hard peak-memory guarantee. AAC, M4A and Opus are not enabled. No cloud,
Termux or FFmpeg runtime is required by the importer.

The device test NativeAudioDecoderDeviceTest exercises packaged JNI and
normalization with synthetic 16 kHz fixtures, independently compared to
SoundFile. It does not load a model. See project verification notes for
the distinction between standalone JNI qualification and app acceptance.

## Physical Pixel acceptance (2026-12-04)

Opt-in debug APK installed in place with verified pre-upgrade backup and
matching signing certificate. NativeAudioDecoderDeviceTest passed (0.242s).
CompressedAudioRagDeviceTest passed (3.058s), ingesting two synthetic
compressed files through the actual content URI importer and executing the
existing checksum-pinned full 740M audio encoder and text query. Both
768-dimensional normalized vectors were retrieved from an isolated
in-memory DAO (scores 0.6304337 and 0.62857634); no user's index modified.
These tests do not establish manual picker behavior or semantic ranking
quality. Installed APK hash, rollback backup scope and launch acceptance
are recorded in ACTIVE_WORK.md.

### Tagged MP3 completeness guard

Common decoder fix imported from Droplette commit 78dbc5af. Native MP3
streams with declared playable frame count and both delay/padding
metadata must decode exactly that frame count. This rejects three
reproduced truncated inputs rather than submitting shortened audio
to the embedding model. Untagged bitrate estimates remain untrusted.
Not general corruption detection. Host native regression and Clippy
passed; both Android ABIs and app/test APKs rebuilt. The new
instrumentation test is compiled but not yet run on the phone; the
previous verified installed build is unchanged. AAC stays excluded
because the pinned ISO MP4 demuxer ignores edit lists.

### Vorbis physical-device expansion (2026-12-04)

Enabled Ogg/Vorbis only, not Opus. Both audio/ogg and application/ogg
are container MIME types; unsupported codecs fail at the native decoder.
Added a synthetic 16 kHz Vorbis tone and independent SoundFile PCM16
reference plus an Opus-in-Ogg rejection fixture. All 22 focused JVM
tests, Rust regression, strict Clippy and both ABI/APK builds passed.
In-place update after 146-file checksum-verified backup and signing
certificate match. Four device tests passed in 3.015s: PCM parity,
tagged MP3 truncation, Opus rejection and real 740M retrieval of all
three compressed formats. Three normalized 768D matches scored
0.6304337, 0.6300442, 0.62857634. Installed APK SHA-256:
e1683ead52b35586ec9b04fc5716a060dac09f8e30f3b145aef5e5fc3f008d38.
Original app timestamp/model directory sizes preserved and app relaunched.
Test uses isolated DAO, not personal index or manual picker interaction.
