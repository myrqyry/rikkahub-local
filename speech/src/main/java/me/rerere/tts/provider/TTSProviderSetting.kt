package me.rerere.tts.provider

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import me.rerere.tts.matcha.MatchaTtsConfig
import kotlin.uuid.Uuid

@Serializable
sealed class TTSProviderSetting {
    abstract val id: Uuid
    abstract val name: String

    abstract fun copyProvider(
        id: Uuid = this.id,
        name: String = this.name,
    ): TTSProviderSetting

    @Serializable
    @SerialName("openai")
    data class OpenAI(
        override var id: Uuid = Uuid.random(),
        override var name: String = "OpenAI TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.openai.com/v1",
        val model: String = "gpt-4o-mini-tts",
        val voice: String = "alloy",
        // Preserve MP3 as the default for previously saved OpenAI providers.
        val responseFormat: String = "mp3",
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    /**
     * Explicit self-hosted audio.cpp server. The base URL is the address reachable
     * from THIS Android device, not the desktop's localhost.
     * The server must be configured separately; this does not start it.
     */
    @Serializable
    @SerialName("audio-cpp")
    data class AudioCpp(
        override var id: Uuid = Uuid.random(),
        override var name: String = "audio.cpp (Self-hosted)",
        val baseUrl: String = "",
        val model: String = "",
        val voice: String = "",
    ) : TTSProviderSetting() {
        override fun copyProvider(id: Uuid, name: String): TTSProviderSetting =
            copy(id = id, name = name)
    }

    @Serializable
    @SerialName("gemini")
    data class Gemini(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Gemini TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
        val model: String = "gemini-2.5-flash-preview-tts",
        val voiceName: String = "Kore"
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("system")
    data class SystemTTS(
        override var id: Uuid = Uuid.random(),
        override var name: String = "System TTS",
        val speechRate: Float = 1.0f,
        val pitch: Float = 1.0f,
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("minimax")
    data class MiniMax(
        override var id: Uuid = Uuid.random(),
        override var name: String = "MiniMax TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.minimaxi.com/v1",
        val model: String = "speech-2.6-turbo",
        val voiceId: String = "female-shaonv",
        val speed: Float = 1.0f
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("qwen")
    data class Qwen(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Qwen TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://dashscope.aliyuncs.com/api/v1",
        val model: String = "qwen3-tts-flash",
        val voice: String = "Cherry",
        val languageType: String = "Auto"
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("groq")
    data class Groq(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Groq TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.groq.com/openai/v1",
        val model: String = "canopylabs/orpheus-v1-english",
        val voice: String = "austin"
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("xai")
    data class XAI(
        override var id: Uuid = Uuid.random(),
        override var name: String = "xAI TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.x.ai/v1",
        val voiceId: String = "eve",
        val language: String = "auto"
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("mimo")
    // 默认值仅用于快捷起步 可在设置页任意修改
    data class MiMo(
        override var id: Uuid = Uuid.random(),
        override var name: String = "MiMo TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.xiaomimimo.com/v1",
        val model: String = "mimo-v2.5-tts",
        val voice: String = "mimo_default"
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("elevenlabs")
    data class ElevenLabs(
        override var id: Uuid = Uuid.random(),
        override var name: String = "ElevenLabs TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.elevenlabs.io",
        val model: String = "eleven_multilingual_v2",
        val voiceId: String = "JBFqnCBsd6RMkjVDRZzb",
        val stability: Float = 0.5f,
        val similarityBoost: Float = 0.75f,
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    /**
     * 阶跃星辰 Step TTS (step-tts-mini / step-tts-vivid / stepaudio-2.5-tts)。
     *
     * 与 Step ASR 共用同一个 baseUrl 与鉴权方式 (Authorization: Bearer API_KEY),
     * 走 OpenAI 兼容的 [POST /v1/audio/speech] 非流式接口, 服务端一次性返回完整音频
     * 二进制 (默认 mp3, 也可选 wav/pcm/opus/flac)。客户端把整段音频包成一个 AudioChunk
     * 发出, 由 TtsSynthesizer 统一收集后交给播放器。
     *
     * 仅 stepaudio-2.5-tts 模型支持 [instruction] 字段 (全局语境, ≤200 字符), 其它模型
     * (step-tts-mini / step-tts-vivid / step-tts-2) 会忽略该字段, 留空时不下发。
     *
     * 官方文档:
     * - 模型总览: https://platform.stepfun.com/docs/zh/guides/models/stepaudio-2.5-tts
     * - 开发指南: https://platform.stepfun.com/docs/zh/guides/developer/tts
     */
    @Serializable
    @SerialName("step")
    data class Step(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Step TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.stepfun.com",
        // step-tts-mini | step-tts-vivid | stepaudio-2.5-tts | step-tts-2
        val model: String = "step-tts-mini",
        // 完整 voice-id 列表见开发指南; 默认值与官方 SDK 一致
        val voice: String = "elegantgentle-female",
        // mp3 | wav | pcm | opus | flac; 注意 StepFun API 使用 camelCase 字段名
        val responseFormat: String = "mp3",
        // 0.5 - 2.0, 1.0 为正常语速
        val speed: Float = 1.0f,
        // 0.1 - 2.0, 1.0 为正常音量
        val volume: Float = 1.0f,
        // 8000 | 16000 | 22050 | 24000
        val sampleRate: Int = 24000,
        // 仅 stepaudio-2.5-tts 生效; ≤200 字符, 留空时不下发
        val instruction: String = "",
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("tiktok-cloud")
    data class TikTok(
        override var id: Uuid = Uuid.random(),
        override var name: String = "TikTok TTS (Cloud)",
        val voice: String = "en_us_001",
    ) : TTSProviderSetting() {
        override fun copyProvider(id: Uuid, name: String): TTSProviderSetting =
            copy(id = id, name = name)
    }

    @Serializable
    @SerialName("fish-audio")
    data class FishAudio(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Fish Audio TTS",
        val apiKey: String = "",
        val baseUrl: String = "https://api.fish.audio",
        val model: String = "s2.1-pro",
        val referenceId: String = "",
        val temperature: Float = 0.7f,
        val speed: Float = 1.0f,
        val format: String = "mp3",
        val topP: Float = 0.7f,
        val chunkLength: Int = 300,
        val normalize: Boolean = true,
        val latency: String = "normal",
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("pocket-tts")
    data class PocketTts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Pocket TTS (Local)",
        val modelPath: String = "",
        // Core quality knobs
        val flowSteps: Int = 4,
        val temperature: Float = 0.8f,
        // Full config — surfaced in the settings UI
        val maxFrames: Int = 1000,
        val framesAfterEos: Int = 0,
        val eosThreshold: Float = 0.5f,
        val intraThreads: Int = 4,
        val seed: Long = -1,
        // UX helper (non-synth)
        val hfLink: String = "https://huggingface.co/soniqo/Pocket-TTS-100M-ONNX-INT8",
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("kitten-tts")
    data class KittenTts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Kitten TTS (Local)",
        val modelPath: String = "",
        val voice: String = "expr-voice-2-m",
        val speed: Float = 1.0f,
        val hfLink: String = "https://huggingface.co/KittenML/kitten-tts-nano-0.1",
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("qwen3-tts")
    data class Qwen3Tts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Qwen3 TTS (Local)",
        val modelPath: String = "",
        // english | chinese | japanese | korean | german | french | spanish |
        // italian | portuguese | russian | auto
        val language: String = "auto",
        val hfLink: String = "https://huggingface.co/litert-community/Qwen3-TTS-12Hz-0.6B-Base",
    ) : TTSProviderSetting() {
        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting {
            return this.copy(
                id = id,
                name = name,
            )
        }
    }

    @Serializable
    @SerialName("phonon-tts")
    data class PhononTts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Phonon 31M (Local)",
        val modelPath: String = "",
        val voice: String = "freya",
        val speed: Float = 1f,
        val hfLink: String = "https://huggingface.co/litert-community/phonon-31m-en",
    ) : TTSProviderSetting() {
        init { require(speed.isFinite() && speed in 0.5f..2f) { "Phonon speed must be 0.5..2.0" } }
        override fun copyProvider(id: Uuid, name: String): TTSProviderSetting =
            copy(id = id, name = name)
    }

    @Serializable
    @SerialName("kokoro-tts")
    data class KokoroTts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Kokoro 82M (Local)",
        val modelPath: String = "",
        val voice: String = "af_heart",
        val speed: Float = 1f,
        val hfLink: String = "https://huggingface.co/litert-community/Kokoro-82M",
    ) : TTSProviderSetting() {
        init { require(speed.isFinite() && speed in 0.5f..2f) { "Kokoro speed must be 0.5..2.0" } }
        override fun copyProvider(id: Uuid, name: String): TTSProviderSetting =
            copy(id = id, name = name)
    }

    @Serializable
    @SerialName("supertonic3-tts")
    data class Supertonic3Tts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Supertonic 3 (Local CPU)",
        val modelPath: String = "",
        val speaker: Int = 0,
        val language: String = "en",
        val speed: Float = 1f,
        val steps: Int = 5,
        val seed: Int = -1,
    ) : TTSProviderSetting() {
        init {
            require(speaker in 0..9)
            require(language in me.rerere.tts.supertonic.Supertonic3Bundle.languages)
            require(speed.isFinite() && speed in .5f..2f)
            require(steps in 1..10)
            require(seed >= -1)
        }
        override fun copyProvider(id: Uuid, name: String): TTSProviderSetting = copy(id = id, name = name)
    }

    @Serializable
    @SerialName("matcha-tts")
    data class MatchaTts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Matcha TTS (Local)",
        val modelPath: String = "",
        val speechSpeed: Float = 1.0f,
        val durationScale: Float = 1.0f,
        val flowSteps: Int = 10,
        val seed: Long? = null,
        val hfLink: String = "https://huggingface.co/litert-community/Matcha-TTS",
    ) : TTSProviderSetting() {
        init {
            MatchaTtsConfig(speechSpeed, durationScale, flowSteps, seed)
        }

        override fun copyProvider(
            id: Uuid,
            name: String,
        ): TTSProviderSetting = copy(id = id, name = name)
    }

    @Serializable
    @SerialName("scyllasband-tts")
    data class ScyllaTts(
        override var id: Uuid = Uuid.random(),
        override var name: String = "Scylla's Band (Local)",
        val modelPath: String = "",
        val voice: String = "scylla",
        val language: String = "en_us",
        val energy: Float = 2f,
        val tension: Float = 2f,
        val valence: Float = 2f,
        val assertiveness: Float = 2f,
        val seed: Long? = null,
        // Defaults preserve the behavior of previously saved Scylla providers.
        val speed: Float = 1f,
        val steps: Int = 0, // 0 = bundle default.
        val sampler: String = "default",
    ) : TTSProviderSetting() {
        init {
            require(listOf(energy, tension, valence, assertiveness).all { it.isFinite() && it in 0f..4f })
            require(speed.isFinite() && speed in 0.5f..1.5f) { "Scylla speed must be within 0.5..1.5" }
            require(steps in 0..32) { "Scylla flow steps must be within 0..32 (0 = default)" }
            require(sampler in setOf("default", "euler", "heun")) { "Unknown Scylla sampler: $sampler" }
        }
        override fun copyProvider(id: Uuid, name: String): TTSProviderSetting =
            copy(id = id, name = name)
    }

    companion object {
        val Types by lazy {
            listOf(
                OpenAI::class,
                AudioCpp::class,
                Gemini::class,
                SystemTTS::class,
                MiniMax::class,
                Qwen::class,
                Groq::class,
                XAI::class,
                MiMo::class,
                ElevenLabs::class,
                Step::class,
                FishAudio::class,
                TikTok::class,
                PocketTts::class,
                KittenTts::class,
                Qwen3Tts::class,
                MatchaTts::class,
                Supertonic3Tts::class,
                PhononTts::class,
                KokoroTts::class,
                ScyllaTts::class,
            )
        }
    }
}
