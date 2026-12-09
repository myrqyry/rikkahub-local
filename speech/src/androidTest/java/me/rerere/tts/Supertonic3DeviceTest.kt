package me.rerere.tts

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.runBlocking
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
import java.nio.FloatBuffer

@RunWith(AndroidJUnit4::class)
class Supertonic3DeviceTest {
    @Test fun nativeProviderCoexistsWithAppOrt() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Explicit device qualification requested", args.getString("supertonicQualification") == "true")
        assertTrue("Native runtime packaged", Supertonic3Bundle.runtimeAvailable(ctx))
        val dir = File(ctx.filesDir, "supertonic-qualification")
        val ort = OrtEnvironment.getEnvironment()
        fun checkOrt() {
            assertEquals("1.25.0", ort.version)
            val bytes = android.util.Base64.decode("CAk6RgoQCgF4EgF5IghJZGVudGl0eRIIaWRlbnRpdHlaEwoBeBIOCgwIARIICgIIAQoCCAJiEwoBeRIOCgwIARIICgIIAQoCCAJCBAoAEA0=", android.util.Base64.DEFAULT)
            ort.createSession(bytes).use { identity ->
                OnnxTensor.createTensor(ort, FloatBuffer.wrap(floatArrayOf(1f, 2f)), longArrayOf(1, 2)).use { input ->
                    identity.run(mapOf("x" to input)).use { result ->
                        val out = result[0] as OnnxTensor
                        assertArrayEquals(floatArrayOf(1f, 2f), out.floatBuffer.let { b -> FloatArray(b.remaining()).also { b.get(it) } }, 0f)
                    }
                }
            }
        }
        checkOrt()
        val manager = TTSManager(ctx)
        val setting = TTSProviderSetting.Supertonic3Tts(modelPath=dir.absolutePath, seed=42)
        manager.onSessionStart(setting)
        try {
            val text = "The weather is lovely today."
            val first = manager.generateSpeech(setting,TTSRequest(text)).single()
            val second = manager.generateSpeech(setting,TTSRequest(text)).single()
            val another = manager.generateSpeech(setting.copy(speaker=9),TTSRequest(text)).single()
            val spanish = manager.generateSpeech(setting.copy(language="es"),TTSRequest("Hola, hoy hace un día precioso.")).single()
            for ((name, chunk) in listOf("en0" to first,"en9" to another,"es0" to spanish)) {
                assertEquals(AudioFormat.PCM,chunk.format)
                assertEquals(44100,chunk.sampleRate)
                assertTrue(chunk.isLast)
                assertEquals("cpu",chunk.metadata["backend"])
                assertTrue(chunk.data.size > 22050)
                assertTrue(chunk.data.any { it != 0.toByte() })
                val bytes = chunk.data
                val wav=ByteBuffer.allocate(44+bytes.size).order(ByteOrder.LITTLE_ENDIAN)
                wav.put("RIFF".toByteArray()).putInt(36+bytes.size).put("WAVEfmt ".toByteArray())
                    .putInt(16).putShort(1).putShort(1).putInt(44100).putInt(88200)
                    .putShort(2).putShort(16).put("data".toByteArray()).putInt(bytes.size).put(bytes)
                File(ctx.filesDir,"supertonic-$name.wav").writeBytes(wav.array())
                android.util.Log.i("SupertonicQualification", "REAL_PROVIDER $name bytes=${chunk.data.size}")
            }
            assertArrayEquals(first.data,second.data)
            assertFalse(first.data.contentEquals(another.data))
            checkOrt()
        } finally { manager.onSessionEnd() }
    }
}
