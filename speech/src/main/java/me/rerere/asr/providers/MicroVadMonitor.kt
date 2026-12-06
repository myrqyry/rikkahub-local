package me.rerere.asr.providers

import java.io.DataInputStream
import java.io.InputStream
import java.security.MessageDigest

/** Bounded import of the exact qualified weights, without loading JNI. */
object MicroVadModel {
    fun read(input: InputStream): ByteArray {
        val bytes = ByteArray(34328)
        val data = DataInputStream(input)
        data.readFully(bytes)
        require(data.read() == -1) { "Wrong Micro VAD model size" }
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        require(digest == "7aa4db6d5fb7c5358609f6931e7847d303c16a43d178638bc14104f50d7eff5f") {
            "Wrong Micro VAD model hash"
        }
        return bytes
    }
}

internal interface MicroVadDetector : AutoCloseable {
    fun feed(pcm: ShortArray): ByteArray
}

/** Advisory score only. Confined to the existing ASR worker; never filters PCM. */
internal class MicroVadMonitor(private var detector: MicroVadDetector?) : AutoCloseable {
    private val recent = ArrayDeque<Int>(5)
    var warning: String? = null
        private set

    fun observe(pcm: ShortArray): Int? {
        val active = detector ?: return null
        try {
            for (score in active.feed(pcm)) {
                if (recent.size == 5) recent.removeFirst()
                recent.addLast(score.toInt() and 255)
            }
            return if (recent.isEmpty()) null else recent.sum() / recent.size
        } catch (failure: Exception) {
            warning = failure.message ?: "Micro VAD failed"
            close()
            return null
        } catch (failure: LinkageError) {
            warning = "Micro VAD runtime unavailable"
            close()
            return null
        }
    }

    override fun close() {
        val active = detector
        detector = null
        recent.clear()
        try {
            active?.close()
        } catch (_: Exception) {
            warning = warning ?: "Micro VAD close failed"
        } catch (_: LinkageError) {
            warning = warning ?: "Micro VAD runtime unavailable"
        }
    }

    companion object {
        fun open(input: InputStream): MicroVadMonitor {
            val native = MicroVadNative(MicroVadModel.read(input))
            return MicroVadMonitor(object : MicroVadDetector {
                override fun feed(pcm: ShortArray) = native.feed(pcm)
                override fun close() = native.close()
            })
        }
    }
}
