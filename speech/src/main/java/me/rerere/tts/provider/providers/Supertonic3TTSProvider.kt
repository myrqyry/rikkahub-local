package me.rerere.tts.provider.providers

import android.content.Context
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.rerere.tts.model.AudioChunk
import me.rerere.tts.model.AudioFormat
import me.rerere.tts.model.TTSRequest
import me.rerere.tts.provider.TTSProvider
import me.rerere.tts.provider.TTSProviderSetting
import me.rerere.tts.supertonic.Supertonic3Bundle
import java.io.File

/** Optional fixed-model native CPU provider. The runtime is never auto-downloaded. */
class Supertonic3TTSProvider : TTSProvider<TTSProviderSetting.Supertonic3Tts> {
    private class Intent(val modelPath: String)
    private data class Session(val intent: Intent, val engine: OfflineTts)
    private val lock = Mutex()
    private val cleanup = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var intent: Intent? = null
    private var session: Session? = null

    override val reusesEngine = true
    override fun onSessionStart(setting: TTSProviderSetting.Supertonic3Tts) {
        intent = Intent(setting.modelPath)
        retireStale()
    }
    override fun onSessionEnd() {
        intent = null
        retireStale()
    }
    private fun retireStale() {
        cleanup.launch {
            lock.withLock {
                session?.takeIf { it.intent !== intent }?.let {
                    session = null
                    it.engine.free()
                }
            }
        }
    }

    override fun generateSpeech(context: Context, providerSetting: TTSProviderSetting.Supertonic3Tts, request: TTSRequest): Flow<AudioChunk> = flow {
        val text = request.text.trim()
        if (text.isEmpty()) {
            emit(AudioChunk(ByteArray(0), AudioFormat.PCM, Supertonic3Bundle.SAMPLE_RATE, true))
            return@flow
        }
        require(text.length <= 512) { "Supertonic speech chunk exceeds 512 characters" }
        check(Supertonic3Bundle.runtimeAvailable(context)) { "Supertonic native CPU runtime is not packaged in this build" }
        val owner = intent
        val job = currentCoroutineContext()
        val result = lock.withLock {
            job.ensureActive()
            if (intent !== owner) throw CancellationException("Superseded Supertonic session")
            require(owner == null || owner.modelPath == providerSetting.modelPath) { "Supertonic session model changed" }
            fun open(): OfflineTts {
                val root = Supertonic3Bundle.verify(File(providerSetting.modelPath))
                job.ensureActive()
                return OfflineTts(config = Supertonic3Bundle.nativeConfig(root))
            }
            val existing = session?.takeIf { owner != null && it.intent === owner }
            val engine = existing?.engine ?: run {
                session?.engine?.free()
                session = null
                open().also { if (owner != null) session = Session(owner, it) }
            }
            try {
                job.ensureActive()
                if (intent !== owner) throw CancellationException("Superseded Supertonic session")
                check(engine.sampleRate() == Supertonic3Bundle.SAMPLE_RATE &&
                    engine.numSpeakers() == Supertonic3Bundle.SPEAKERS) { "Unexpected Supertonic native model contract" }
                val options = GenerationConfig(
                    speed = providerSetting.speed, sid = providerSetting.speaker,
                    numSteps = providerSetting.steps,
                    extra = mapOf("lang" to providerSetting.language, "seed" to providerSetting.seed.toString()),
                )
                val generated = engine.generateWithConfigAndCallback(text, options) {
                    if (job.isActive && intent === owner) 1 else 0
                }
                job.ensureActive()
                if (intent !== owner) throw CancellationException("Superseded Supertonic session")
                Supertonic3Bundle.pcm16(generated.samples, generated.sampleRate)
            } catch (cause: Throwable) {
                if (session?.engine === engine) {
                    session = null
                    engine.free()
                }
                throw cause
            } finally {
                if (owner == null) engine.free()
            }
        }
        emit(AudioChunk(result, AudioFormat.PCM, Supertonic3Bundle.SAMPLE_RATE, true,
            mapOf("provider" to "supertonic3-tts", "backend" to "cpu", "voice" to providerSetting.speaker.toString())))
    }.flowOn(Dispatchers.IO)
}
