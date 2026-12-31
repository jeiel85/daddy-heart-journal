package com.jeiel.daddyheartjournal.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdtsTest {
    /** AAC-LC 44.1kHz 모노. 머리말의 길이 칸은 머리말까지 센다. */
    private fun frame(body: ByteArray, checked: Boolean = false): ByteArray {
        val head = if (checked) 9 else 7
        val n = body.size + head
        val bytes = intArrayOf(0xFF, if (checked) 0xF0 else 0xF1, 0x50, 0x40 or (n shr 11), n shr 3 and 0xFF, (n and 7 shl 5) or 0x1F, 0xFC) + IntArray(head - 7)
        return bytes.map { it.toByte() }.toByteArray() + body
    }
    private val a = ByteArray(300) { it.toByte() }
    private val b = ByteArray(20) { 7 }
    private fun read(bytes: ByteArray) = Adts(bytes.inputStream()).use { r -> generateSequence { r.next() }.toList() }

    @Test
    fun givesFramesWithoutTheirHeaders() {
        val adts = Adts((frame(a) + frame(b, checked = true)).inputStream())
        assertArrayEquals(a, adts.next())
        assertArrayEquals(b, adts.next())
        assertNull(adts.next())
        assertEquals(44_100, adts.rate)
        assertEquals(1, adts.channels)
        assertArrayEquals(byteArrayOf(0x12, 0x08), adts.config)
    }

    @Test
    fun aRecordingCutShortKeepsTheWholeFrames() {
        assertEquals(1, read(frame(a) + frame(a).copyOf(100)).size)
        assertEquals(1, read(frame(a) + byteArrayOf(-1, -15)).size)
        assertEquals(0, read(ByteArray(0)).size)
    }

    @Test
    fun skipsGarbageBeforeAHeader() {
        val frames = read(byteArrayOf(0, 1, 2, -1, 3) + frame(b) + byteArrayOf(9) + frame(a))
        assertEquals(listOf(20, 300), frames.map { it.size })
    }
}
