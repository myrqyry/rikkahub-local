package me.rerere.asr.providers

import org.junit.Assert.*
import org.junit.Test

class MicroVadMonitorTest {
    private class Detector(var next: ByteArray) : MicroVadDetector {
        var closed = false
        var received = shortArrayOf()
        var fail = false
        override fun feed(pcm: ShortArray): ByteArray {
            received = pcm.copyOf()
            if (fail) error("detector failed")
            return next
        }
        override fun close() { closed = true }
    }

    @Test fun modelImportRejectsShortLongAndWrongHash() {
        assertThrows(java.io.EOFException::class.java) {
            MicroVadModel.read(ByteArray(34327).inputStream())
        }
        assertThrows(IllegalArgumentException::class.java) {
            MicroVadModel.read(ByteArray(34329).inputStream())
        }
        assertThrows(IllegalArgumentException::class.java) {
            MicroVadModel.read(ByteArray(34328).inputStream())
        }
    }

    @Test fun unsignedScoresAndRollingWindow() {
        val detector = Detector(byteArrayOf(255.toByte(), 0, 255.toByte()))
        val monitor = MicroVadMonitor(detector)
        val pcm = shortArrayOf(-32768, 0, 32767)
        assertEquals(170, monitor.observe(pcm))
        assertArrayEquals(pcm, detector.received)
        detector.next = byteArrayOf(0, 0, 0)
        assertEquals(51, monitor.observe(pcm))
        detector.next = byteArrayOf()
        assertEquals(51, monitor.observe(pcm))
        monitor.close()
        assertTrue(detector.closed)
    }

    @Test fun optionalDetectorFailureDoesNotEscapeToSpeechRecognition() {
        val detector = Detector(byteArrayOf(127))
        val monitor = MicroVadMonitor(detector)
        assertEquals(127, monitor.observe(shortArrayOf(1)))
        detector.fail = true
        assertNull(monitor.observe(shortArrayOf(2)))
        assertTrue(detector.closed)
        assertNotNull(monitor.warning)
        assertNull(monitor.observe(shortArrayOf(3)))
        monitor.close()
    }
}
