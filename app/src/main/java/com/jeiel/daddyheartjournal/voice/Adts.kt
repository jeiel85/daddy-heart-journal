package com.jeiel.daddyheartjournal.voice

import java.io.BufferedInputStream
import java.io.Closeable
import java.io.InputStream

/**
 * ADTS로 적은 AAC를 묶음 하나씩 읽는다. 묶음마다 붙은 머리말은 떼고 준다.
 * 안드로이드의 MediaExtractor는 머리말을 떼지 않고 주는 기기가 있어(레노버 TB320FC), 그대로 m4a에 담으면 열리지 않는다.
 */
class Adts(input: InputStream) : Closeable {
    private val input = BufferedInputStream(input, 64 * 1024)
    var rate = 0; private set
    var channels = 0; private set

    /** 디코더에 알려 줄 AudioSpecificConfig 두 바이트. */
    var config = ByteArray(0); private set

    /** 다음 묶음. 끝이거나 묶음이 중간에 잘렸으면 null. */
    fun next(): ByteArray? {
        val head = read(7) ?: return null
        fun at(i: Int) = head[i].toInt() and 0xFF
        // 자리가 어긋나 있으면 다음 머리말이 나올 때까지 한 칸씩 민다.
        while (at(0) != 0xFF || at(1) and 0xF6 != 0xF0 || length(head) <= headSize(head) || (at(2) shr 2 and 0xF) >= RATES.size) {
            head.copyInto(head, 0, 1, 7)
            val b = input.read()
            if (b < 0) return null
            head[6] = b.toByte()
        }
        val size = headSize(head)
        if (size == 9) read(2) ?: return null
        if (config.isEmpty()) {
            val kind = (at(2) shr 6) + 1
            val speed = at(2) shr 2 and 0xF
            channels = (at(2) and 1 shl 2) or (at(3) shr 6)
            rate = RATES[speed]
            config = byteArrayOf((kind shl 3 or (speed shr 1)).toByte(), (speed and 1 shl 7 or (channels shl 3)).toByte())
        }
        return read(length(head) - size)
    }

    private fun headSize(head: ByteArray) = if (head[1].toInt() and 1 == 1) 7 else 9
    private fun length(head: ByteArray) = (head[3].toInt() and 3 shl 11) or (head[4].toInt() and 0xFF shl 3) or (head[5].toInt() and 0xFF shr 5)

    private fun read(size: Int): ByteArray? {
        val out = ByteArray(size)
        var done = 0
        while (done < size) { val n = input.read(out, done, size - done); if (n < 0) return null; done += n }
        return out
    }

    override fun close() = input.close()

    private companion object {
        val RATES = intArrayOf(96_000, 88_200, 64_000, 48_000, 44_100, 32_000, 24_000, 22_050, 16_000, 12_000, 11_025, 8_000, 7_350)
    }
}
