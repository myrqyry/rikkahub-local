package me.rerere.asr.providers;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Explicitly owned, local streaming VAD. Scores are unsigned bytes, not decisions. */
public final class MicroVadNative implements AutoCloseable {
    private static final String MODEL_HASH =
        "7aa4db6d5fb7c5358609f6931e7847d303c16a43d178638bc14104f50d7eff5f";
    private long handle;

    public MicroVadNative(byte[] model) {
        if (model == null || model.length != 34328) throw new IllegalArgumentException("Wrong VAD model");
        byte[] copy = model.clone();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(copy);
            for (int i = 0; i < digest.length; i++) {
                int expected = Integer.parseInt(MODEL_HASH.substring(i * 2, i * 2 + 2), 16);
                if ((digest[i] & 255) != expected) throw new IllegalArgumentException("Wrong VAD model hash");
            }
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
        System.loadLibrary("micro_vad_jni");
        handle = create(copy);
        if (handle == 0) throw new IllegalStateException("Native VAD initialization failed");
    }

    /** 16 kHz mono PCM, up to one second. Call on a worker, not the audio callback. */
    public synchronized byte[] feed(short[] pcm) {
        if (handle == 0) throw new IllegalStateException("VAD closed");
        if (pcm == null || pcm.length > 16000) throw new IllegalArgumentException("Invalid PCM");
        byte[] result = process(handle, pcm);
        if (result == null) {
            close();
            throw new IllegalStateException("Native VAD stream failed");
        }
        return result;
    }

    @Override public synchronized void close() {
        if (handle != 0) {
            destroy(handle);
            handle = 0;
        }
    }

    private static native long create(byte[] model);
    private static native byte[] process(long handle, short[] pcm);
    private static native void destroy(long handle);
}
