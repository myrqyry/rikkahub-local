package me.rerere.rikkahub.data.ai

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.rerere.tts.model.AudioFormat
import me.rerere.tts.model.TTSRequest
import me.rerere.tts.provider.TTSManager
import me.rerere.tts.provider.TTSProviderSetting
import me.rerere.tts.supertonic.Supertonic3Bundle
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Explicit acceptance against the installed app and its staged local model.
 * Does not change saved provider settings or play audible output. */
@RunWith(AndroidJUnit4::class)
class Supertonic3InstalledProviderTest {
    @Test fun installedProviderGeneratesRealSpeech(): Unit = runBlocking {
        val instrument = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("supertonicQualification") == "true")
        val ctx = instrument.targetContext
        assertTrue(Supertonic3Bundle.runtimeAvailable(ctx))
        val dir = Supertonic3Bundle.verify(File(ctx.filesDir, "local-models/tts-supertonic3"))
        val manager = TTSManager(ctx)
        val setting = TTSProviderSetting.Supertonic3Tts(modelPath = dir.absolutePath, seed = 42)
        assertTrue(manager.reusesEngine(setting))
        manager.onSessionStart(setting)
        try {
            val start = android.os.SystemClock.elapsedRealtime()
            val chunk = withTimeout(60_000) {
                manager.generateSpeech(setting, TTSRequest("Hello, this is a local audio test.")).single()
            }
            val elapsed = android.os.SystemClock.elapsedRealtime() - start
            assertEquals(AudioFormat.PCM, chunk.format)
            assertEquals(44100, chunk.sampleRate)
            assertTrue(chunk.isLast)
            assertEquals("cpu", chunk.metadata["backend"])
            assertTrue(chunk.data.size > 88200)
            val pcm = ByteBuffer.wrap(chunk.data).order(ByteOrder.LITTLE_ENDIAN)
            var peak = 0
            while (pcm.hasRemaining()) peak = maxOf(peak, kotlin.math.abs(pcm.short.toInt()))
            assertTrue(peak in 33..29205)
            android.util.Log.i("SupertonicInstalled", "REAL_APP_PCM samples=${chunk.data.size / 2} hz=44100 peak=$peak elapsed_ms=$elapsed")
        } finally {
            manager.onSessionEnd()
        }
    }
}
