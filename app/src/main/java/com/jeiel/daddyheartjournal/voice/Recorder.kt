package com.jeiel.daddyheartjournal.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

/**
 * 마이크 녹음. 끝맺지 못해도 앞부분을 읽을 수 있는 ADTS로 적는다.
 * 녹음하다 앱이 죽어도 [VoiceFiles.finish]로 거기까지의 말을 되찾을 수 있다.
 */
class Recorder(private val context: Context) {
    private var recorder: MediaRecorder? = null

    fun start(file: File): Boolean {
        @Suppress("DEPRECATION")
        val next = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        return try {
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setAudioChannels(1)
            next.setAudioSamplingRate(44_100)
            next.setAudioEncodingBitRate(96_000)
            next.setOutputFile(file.path)
            next.prepare()
            next.start()
            recorder = next
            true
        } catch (e: Exception) {
            Log.e("Recorder", "녹음을 시작하지 못함", e)
            next.release()
            false
        }
    }

    fun pause() { recorder?.pause() }
    fun resume() { recorder?.resume() }

    /** 지난번에 물은 뒤로 가장 컸던 소리. 0~32767. */
    fun loudness(): Int = recorder?.let { runCatching { it.maxAmplitude }.getOrDefault(0) } ?: 0

    fun stop() {
        val last = recorder ?: return
        recorder = null
        // 시작하자마자 멈추면 담긴 소리가 없어 예외가 난다. 빈 파일은 다음 단계에서 걸러진다.
        runCatching { last.stop() }.onFailure { Log.w("Recorder", "녹음을 끝맺지 못함", it) }
        last.release()
    }
}
