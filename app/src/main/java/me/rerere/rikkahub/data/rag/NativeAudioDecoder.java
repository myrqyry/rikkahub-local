package me.rerere.rikkahub.data.rag;

import androidx.annotation.Keep;
import me.rerere.rikkahub.BuildConfig;

/** Optional local decoder; the default APK has no additional native dependency. */
@Keep
public final class NativeAudioDecoder {
    private NativeAudioDecoder() {}
    private static final class Library {
        static final boolean AVAILABLE = load();
        private static boolean load() {
            if (!BuildConfig.SYMPHONIA_AUDIO) return false;
            try {
                System.loadLibrary("symphonia_jni");
                return true;
            } catch (LinkageError e) {
                return false;
            }
        }
    }
    public static boolean available() { return Library.AVAILABLE; }

    @Keep
    public static final class Pcm {
        public final int rate, channels;
        public final float[] samples;
        public Pcm(int rate, int channels, float[] samples) {
            this.rate = rate;
            this.channels = channels;
            this.samples = samples;
        }
    }

    public static native Pcm decode(byte[] input, int maxSamples);
}
