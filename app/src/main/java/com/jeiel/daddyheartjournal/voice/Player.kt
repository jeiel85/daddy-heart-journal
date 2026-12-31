package com.jeiel.daddyheartjournal.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

data class Playing(val voiceId: Long, val position: Long, val length: Long, val isPlaying: Boolean)

/** 한 번에 하나만 듣는다. 다른 것을 누르면 앞의 것은 멈춘다. */
class Player(context: Context, private val scope: CoroutineScope) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val state = MutableStateFlow<Playing?>(null)
    val playing: StateFlow<Playing?> = state
    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    private val onFocus = AudioManager.OnAudioFocusChangeListener { if (it < 0) pause() }
    private val request = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes).setOnAudioFocusChangeListener(onFocus).build() else null

    /** 듣는 중이면 멈추고, 멈춰 있으면 이어 듣는다. 열지 못하면 false. */
    fun toggle(voiceId: Long, file: File): Boolean {
        val now = state.value
        if (now?.voiceId == voiceId) { if (now.isPlaying) pause() else resume(); return true }
        stop()
        val next = MediaPlayer()
        return try {
            next.setAudioAttributes(attributes)
            next.setDataSource(file.path)
            next.prepare()
            next.setOnCompletionListener { stop() }
            player = next
            state.value = Playing(voiceId, 0, next.duration.toLong(), false)
            resume()
            true
        } catch (e: Exception) {
            Log.e("Player", "녹음을 열지 못함", e)
            next.release()
            false
        }
    }

    private fun resume() {
        val p = player ?: return
        @Suppress("DEPRECATION")
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) audio.requestAudioFocus(request!!) else audio.requestAudioFocus(onFocus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        if (granted != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        p.start()
        tick()
        ticker = scope.launch { while (true) { delay(100); tick() } }
    }

    fun pause() {
        val p = player ?: return
        ticker?.cancel()
        if (p.isPlaying) p.pause()
        tick()
        release()
    }

    fun seek(voiceId: Long, fraction: Float) {
        val now = state.value?.takeIf { it.voiceId == voiceId } ?: return
        player?.seekTo((now.length * fraction).toInt())
        state.value = now.copy(position = (now.length * fraction).toLong())
    }

    fun stop() {
        ticker?.cancel()
        player?.release()
        player = null
        if (state.value != null) release()
        state.value = null
    }

    private fun tick() { val p = player ?: return; state.value = state.value?.copy(position = p.currentPosition.toLong(), isPlaying = p.isPlaying) }

    private fun release() {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) audio.abandonAudioFocusRequest(request!!) else audio.abandonAudioFocus(onFocus)
    }
}
