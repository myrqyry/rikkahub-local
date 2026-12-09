package me.rerere.tts.supertonic

import java.io.File
import kotlinx.serialization.json.Json
import me.rerere.tts.provider.TTSProviderSetting
import org.junit.Assert.*
import org.junit.Test

class Supertonic3ContractTest {
    @Test fun providerRegistrationAndSettingsRoundTrip() {
        val setting = TTSProviderSetting.Supertonic3Tts(modelPath="/models/supertonic", speaker=9, language="es", speed=1.1f, steps=6, seed=42)
        val json=Json { ignoreUnknownKeys=true }
        assertTrue(TTSProviderSetting.Types.contains(TTSProviderSetting.Supertonic3Tts::class))
        assertEquals(setting,json.decodeFromString(TTSProviderSetting.serializer(),json.encodeToString(TTSProviderSetting.serializer(),setting)))
        assertEquals(setting.copy(name="Custom"),setting.copyProvider(name="Custom"))
    }
    @Test fun noVoiceOrBackendSubstitution() {
        for (make in listOf<()->Unit>(
            { TTSProviderSetting.Supertonic3Tts(speaker=-1) },
            { TTSProviderSetting.Supertonic3Tts(speaker=10) },
            { TTSProviderSetting.Supertonic3Tts(language="unknown") },
            { TTSProviderSetting.Supertonic3Tts(speed=Float.NaN) },
            { TTSProviderSetting.Supertonic3Tts(steps=0) },
            { TTSProviderSetting.Supertonic3Tts(seed=-2) }
        )) assertThrows(IllegalArgumentException::class.java) { make() }
    }
    @Test fun unqualifiedBundleNeverReachesNativeEngine() {
        val dir=kotlin.io.path.createTempDirectory("supertonic-invalid-").toFile()
        try {
            for(name in Supertonic3Bundle.requiredFiles) File(dir,name).writeText("invalid")
            assertThrows(IllegalArgumentException::class.java) { Supertonic3Bundle.verify(dir) }
        } finally {dir.deleteRecursively()}
    }
    @Test fun pcmPreservesFiniteQuietSamplesAndRejectsInvalidAudio() {
        val result=Supertonic3Bundle.pcm16(floatArrayOf(-.5f,0f,.5f),44100)
        assertArrayEquals(byteArrayOf(0,-64,0,0,0,64),result)
        assertThrows(IllegalArgumentException::class.java) { Supertonic3Bundle.pcm16(floatArrayOf(Float.NaN),44100) }
        assertThrows(IllegalArgumentException::class.java) { Supertonic3Bundle.pcm16(floatArrayOf(0f),44100) }
        assertThrows(IllegalArgumentException::class.java) { Supertonic3Bundle.pcm16(floatArrayOf(.5f),24000) }
    }
}
