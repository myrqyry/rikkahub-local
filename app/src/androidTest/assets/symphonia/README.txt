Synthetic 440 Hz, 0.2 second, 16 kHz mono sine fixtures generated with
FFmpeg lavfi sine, FLAC or libmp3lame (32k). PCM16 references are
independent host SoundFile float32 decoding, rounded floor(x*32768+0.5)
and clipped to int16, little-endian. No recording or personal media.

tagged-noise.mp3: deterministic synthetic noise (NumPy RNG seed 42,
the 48 kHz stereo case from Droplette qualify_formats.py; 96,137 source
frames), encoded with FFmpeg libmp3lame and Xing/LAME metadata. Used to
exercise rejection of truncated streams at 25%, 50%, 90% of input.

tone.ogg: same 16 kHz mono synthetic tone encoded with FFmpeg libvorbis;
PCM16 reference generated from independent SoundFile decoding.
unsupported-opus.ogg: 48 kHz mono synthetic tone encoded with libopus;
negative test ensures Ogg container does not imply Vorbis codec.
