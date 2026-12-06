package me.rerere.rikkahub.data.ai

import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mediapipe.tasks.audio.audiotranscriber.AudioTranscriber
import com.google.mediapipe.tasks.core.BaseOptions
import me.rerere.asr.ParakeetMediaPipeModel
import me.rerere.asr.ParakeetSegment
import me.rerere.asr.ParakeetTranscriptAccumulator
import me.rerere.asr.providers.MicroVadNative
import me.rerere.asr.providers.MicroVadModel
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Replay only, no microphone, network, provider preference or transcript persistence. */
@RunWith(AndroidJUnit4::class)
class ParakeetMicroVadDeviceTest {
    @Test fun nativeVadDoesNotAlterLocalTranscription() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fixture = InstrumentationRegistry.getArguments().getString("parakeetFixture")
        assumeTrue("Explicit test fixture required", fixture != null)
        val model = File(context.filesDir, "models/mediapipe-parakeet/${ParakeetMediaPipeModel.filename}")
        assertEquals(ParakeetMediaPipeModel.sizeBytes, model.length())
        val weights = File(context.filesDir, "models/micro-vad/vad-v2.tflite")
            .inputStream().use(MicroVadModel::read)
        val bytes = File(requireNotNull(fixture)).readBytes()
        assertTrue(bytes.size in 32000..320000 && bytes.size % 2 == 0)
        val samples = ShortArray(bytes.size / 2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

        fun replay(withVad: Boolean): String {
            val options = AudioTranscriber.AudioTranscriberOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(model.absolutePath).build())
                .setSampleRateHz(16000)
                .setEnableInterimResults(true)
                .build()
            val engine = AudioTranscriber.createFromOptions(context, options)
            val vad = if (withVad) MicroVadNative(weights) else null
            try {
                engine.prewarm()
                val accumulator = ParakeetTranscriptAccumulator()
                var peak = 0
                var count = 0
                var vadNs = 0L
                val start = System.nanoTime()
                for (offset in samples.indices step 3200) {
                    val chunk = samples.copyOfRange(offset, minOf(offset + 3200, samples.size))
                    if (vad != null) {
                        val before = System.nanoTime()
                        val scores = vad.feed(chunk)
                        vadNs += System.nanoTime() - before
                        for (score in scores) peak = maxOf(peak, score.toInt() and 255)
                        count += scores.size
                    }
                    val result = engine.transcribe(FloatArray(chunk.size) { chunk[it] / 32768f }, false)
                    accumulator.add(result.segments().map {
                        ParakeetSegment(it.fromTimestampMs(), it.toTimestampMs(), it.transcript(), it.isFinal())
                    })
                }
                accumulator.add(engine.finishStream().segments().map {
                    ParakeetSegment(it.fromTimestampMs(), it.toTimestampMs(), it.transcript(), it.isFinal())
                })
                val text = accumulator.text()
                Log.i("ParakeetVadProbe", "RESULT vad=$withVad wallMs=${(System.nanoTime()-start)/1e6} vadMs=${vadNs/1e6} scores=$count peak=$peak text=$text")
                if (withVad) {
                    assertEquals((samples.size / 160 - 2) / 3, count)
                    assertTrue("No speech activation on fixture", peak > 127)
                }
                return text
            } finally {
                vad?.close()
                engine.close()
            }
        }
        val baseline = replay(false)
        val observed = replay(true)
        assertTrue("No recognizable speech: $baseline", baseline.contains("speech", ignoreCase = true))
        assertEquals(baseline, observed)
    }
}
