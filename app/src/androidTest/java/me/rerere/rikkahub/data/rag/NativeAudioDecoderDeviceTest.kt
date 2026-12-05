package me.rerere.rikkahub.data.rag

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.rerere.rikkahub.BuildConfig
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** Tests the actual app JNI entry point and model input normalization without downloading a model. */
@RunWith(AndroidJUnit4::class)
class NativeAudioDecoderDeviceTest {
    @Test fun compressedAudioBecomesCanonicalModelWav() {
        assumeTrue("Opt-in Symphonia build required", BuildConfig.SYMPHONIA_AUDIO)
        assertTrue("Packaged decoder failed to load", NativeAudioDecoder.available())
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        fun read(name: String) = assets.open("symphonia/$name").use { it.readBytes() }

        for (format in listOf("flac", "mp3", "ogg")) {
            val input = read("tone.$format")
            assertThrows(IllegalArgumentException::class.java) {
                NativeAudioDecoder.decode(byteArrayOf(1, 2, 3), 100)
            }
            assertThrows(IllegalArgumentException::class.java) {
                NativeAudioDecoder.decode(input, 1)
            }
            val decoded = NativeAudioDecoder.decode(input, 16_000_000)
            assertEquals(16000, decoded.rate)
            assertEquals(1, decoded.channels)
            assertEquals(3200, decoded.samples.size)
            val wav = EmbeddingGemma2WavNormalizer.normalizePcm(decoded.samples, decoded.rate, decoded.channels)
            assertArrayEquals(wav, EmbeddingGemma2WavNormalizer.normalize(wav))
            val reference = ByteBuffer.wrap(read("tone.$format.pcm16")).order(ByteOrder.LITTLE_ENDIAN)
            val actual = ByteBuffer.wrap(wav, 44, wav.size - 44).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(reference.remaining(), actual.remaining())
            val tolerance = if (format == "flac") 0 else 1
            while (reference.hasRemaining()) {
                assertTrue(abs(reference.short.toInt() - actual.short.toInt()) <= tolerance)
            }
        }
    }
    @Test fun truncatedTaggedMp3IsRejectedBeforePartialPcmEscapesJni() {
        assumeTrue("Opt-in Symphonia build required", BuildConfig.SYMPHONIA_AUDIO)
        assertTrue(NativeAudioDecoder.available())
        val input = InstrumentationRegistry.getInstrumentation().context.assets
            .open("symphonia/tagged-noise.mp3").use { it.readBytes() }
        val full = NativeAudioDecoder.decode(input, 1_000_000)
        assertEquals(192274, full.samples.size)
        for (percentage in listOf(25, 50, 90)) {
            assertThrows(IllegalArgumentException::class.java) {
                NativeAudioDecoder.decode(input.copyOf(input.size * percentage / 100), 1_000_000)
            }
        }
    }
    @Test fun opusInOggContainerIsNotMistakenForVorbis() {
        assumeTrue("Opt-in Symphonia build required", BuildConfig.SYMPHONIA_AUDIO)
        val input = InstrumentationRegistry.getInstrumentation().context.assets
            .open("symphonia/unsupported-opus.ogg").use { it.readBytes() }
        assertThrows(IllegalArgumentException::class.java) {
            NativeAudioDecoder.decode(input, 16_000_000)
        }
    }
}
