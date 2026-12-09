package me.rerere.tts.supertonic

import android.content.Context
import android.os.Build
import java.util.zip.ZipFile
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt

/** Exact qualified Supertonic 3 INT8 bundle; not a generic ONNX loader. */
object Supertonic3Bundle {
    const val SAMPLE_RATE = 44100
    const val SPEAKERS = 10
    const val ARCHIVE_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2"
    val languages = listOf("en","ko","ja","ar","bg","cs","da","de","el","es","et","fi","fr","hi","hr","hu","id","it","lt","lv","nl","pl","pt","ro","ru","sk","sl","sv","tr","uk","vi","na")
    private val files = linkedMapOf(
        "duration_predictor.int8.onnx" to (3700147L to "c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db"),
        "text_encoder.int8.onnx" to (36416150L to "c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff"),
        "vector_estimator.int8.onnx" to (78400833L to "20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd"),
        "vocoder.int8.onnx" to (25991073L to "e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152"),
        "unicode_indexer.bin" to (262144L to "8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30"),
        "voice.bin" to (517168L to "67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8"),
        "tts.json" to (8253L to "42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09"),
    )
    val requiredFiles = files.keys.toList()
    fun runtimeAvailable(context: Context): Boolean {
        val info = context.applicationInfo
        val library = "libsherpa-onnx-jni.so"
        if (File(info.nativeLibraryDir, library).isFile) return true
        // Libraries can also be loaded directly from an installed APK.
        return (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).any { apk ->
            runCatching {
                ZipFile(apk).use { zip ->
                    Build.SUPPORTED_ABIS.any { abi -> zip.getEntry("lib/$abi/$library") != null }
                }
            }.getOrDefault(false)
        }
    }

    fun verify(directory: File): File {
        require(directory.isAbsolute && directory.isDirectory) { "Import the qualified Supertonic 3 model folder" }
        val root = directory.canonicalFile
        for ((name, spec) in files) {
            val file = File(root, name)
            require(file.canonicalFile == file && file.isFile && file.length() == spec.first) { "Missing or invalid Supertonic file: $name" }
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { stream ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = stream.read(buf)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            require(hex == spec.second) { "Supertonic model checksum mismatch: $name" }
        }
        return root
    }

    fun nativeConfig(root: File): OfflineTtsConfig {
        fun path(name: String) = File(root, name).absolutePath
        return OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                supertonic = OfflineTtsSupertonicModelConfig(
                    durationPredictor = path("duration_predictor.int8.onnx"),
                    textEncoder = path("text_encoder.int8.onnx"),
                    vectorEstimator = path("vector_estimator.int8.onnx"),
                    vocoder = path("vocoder.int8.onnx"),
                    ttsJson = path("tts.json"),
                    unicodeIndexer = path("unicode_indexer.bin"),
                    voiceStyle = path("voice.bin"),
                ),
                numThreads = 4, provider = "cpu", debug = false,
            ),
            maxNumSentences = 1, silenceScale = .2f,
        )
    }

    fun pcm16(samples: FloatArray, sampleRate: Int): ByteArray {
        require(sampleRate == SAMPLE_RATE && samples.isNotEmpty() && samples.size <= SAMPLE_RATE * 90) { "Unexpected Supertonic output format or duration" }
        var peak = 0f
        for (v in samples) {
            require(v.isFinite()) { "Non-finite Supertonic output" }
            peak = maxOf(peak, abs(v))
        }
        require(peak >= .001f) { "Silent Supertonic output" }
        val gain = minOf(1f, .8912509f / peak)
        val buffer = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (v in samples) {
            val magnitude = (abs(v) * gain * 32767f).roundToInt()
            buffer.putShort((if (v < 0) -magnitude else magnitude).toShort())
        }
        return buffer.array()
    }
}
