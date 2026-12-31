package com.jeiel.daddyheartjournal.voice

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.log10

object VoiceFiles {
    const val BARS = 48

    /**
     * ADTS 녹음을 어디서나 열리는 m4a로 옮겨 담고 길이(밀리초)를 돌려준다. 소리는 다시 압축하지 않는다.
     * 앱이 죽어 끝이 잘린 녹음은 읽히는 데까지 담는다.
     */
    fun finish(source: File, target: File): Long = Adts(source.inputStream()).use { adts ->
        var frame = adts.next() ?: throw IOException("소리가 없는 녹음")
        val muxer = MediaMuxer(target.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, adts.rate, adts.channels)
            format.setByteBuffer("csd-0", ByteBuffer.wrap(adts.config))
            val out = muxer.addTrack(format)
            muxer.start()
            val info = MediaCodec.BufferInfo()
            var frames = 0L
            while (true) {
                // AAC 한 묶음은 소리 1024개다. ADTS에는 시각이 없어 묶음 수로 센다.
                info.set(0, frame.size, frames * 1024 * 1_000_000 / adts.rate, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                muxer.writeSampleData(out, ByteBuffer.wrap(frame), info)
                frames++
                frame = adts.next() ?: break
            }
            muxer.stop()
            frames * 1024 * 1000 / adts.rate
        } finally {
            muxer.release()
        }
    }

    /** 소리 크기를 0~9로. 사람 귀처럼 로그로 센다. */
    fun level(loudness: Int): Int = if (loudness <= 0) 0 else ((20 * log10(loudness / 32767.0) + 45) / 40 * 9).toInt().coerceIn(0, 9)

    /** 잰 크기들을 [BARS]칸으로 줄인다. 칸마다 가장 큰 값을 남긴다. */
    fun squeeze(levels: List<Int>): String {
        if (levels.isEmpty()) return ""
        val bars = minOf(BARS, levels.size)
        return (0 until bars).joinToString("") { i -> levels.subList(i * levels.size / bars, (i + 1) * levels.size / bars).max().toString() }
    }
}
