package com.spellquest.app.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.spellquest.app.R
import com.spellquest.app.core.game.Settings
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VoiceStatus { STARTING, READY, MISSING }
enum class Cue(val resource: Int, val lengthMs: Long) {
    BUTTON(R.raw.sq_button, 85), CORRECT(R.raw.sq_correct, 520),
    INCORRECT(R.raw.sq_incorrect, 340), LEVEL(R.raw.sq_level, 950),
    REWARD(R.raw.sq_reward, 480), COMBO(R.raw.sq_combo, 330), COUNTDOWN(R.raw.sq_countdown, 110)
}

internal fun isLocalEnglish(language: String, needsNetwork: Boolean, installed: Boolean) =
    language.equals("en", ignoreCase = true) && !needsNetwork && installed

class QuestAudio(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var closed = false
    private val status = MutableStateFlow(VoiceStatus.STARTING)
    val voiceStatus = status.asStateFlow()
    private val voiceList = MutableStateFlow<List<Voice>>(emptyList())
    val voices = voiceList.asStateFlow()
    private var tts: TextToSpeech? = null
    private var playback: MediaPlayer? = null
    private var speechId = 0L
    private var foregroundAudio = false
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(2).build()
    private val loaded = mutableSetOf<Int>()
    private val clips: Map<Cue, Int>
    private val music: Int
    private var songStream = 0
    private var cueStream = 0
    private var musicVolume = 0f

    init {
        pool.setOnLoadCompleteListener { _, sample, result ->
            if (!closed && result == 0) { loaded += sample; updateMusic() }
        }
        clips = Cue.entries.associateWith { pool.load(app, it.resource, 1) }
        music = pool.load(app, R.raw.sq_meadow, 1)
        startEngine()
    }

    fun startEngine() {
        if (closed) return
        tts?.shutdown()
        status.value = VoiceStatus.STARTING
        tts = TextToSpeech(app) { result -> handler.post {
            if (closed) return@post
            val engine = tts
            val available = if (result == TextToSpeech.SUCCESS) runCatching {
                engine?.voices.orEmpty().filter {
                    isLocalEnglish(it.locale.language, it.isNetworkConnectionRequired,
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty())
                }.sortedWith(compareBy<Voice> { it.locale != Locale.US }.thenByDescending { it.quality }.thenBy { it.name })
            }.getOrDefault(emptyList()) else emptyList()
            voiceList.value = available
            status.value = if (available.isEmpty()) VoiceStatus.MISSING else VoiceStatus.READY
            engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = finishUtterance(utteranceId)
                @Deprecated("Android legacy callback")
                override fun onError(utteranceId: String?) = finishUtterance(utteranceId)
            })
        } }
    }

    private fun finishUtterance(id: String?) {
        handler.post { if (!closed && id == speechId.toString()) finishForeground() }
    }

    fun speak(text: String, settings: Settings, rate: Float, recording: String? = null): Boolean {
        if (closed || text.isBlank() || settings.speechVolume <= 0f) return false
        stopForeground()
        val volume = settings.speechVolume.coerceIn(0f, 1f)
        if (!recording.isNullOrBlank() && File(recording).isFile) {
            val player = MediaPlayer()
            playback = player
            val started = runCatching {
                player.setAudioAttributes(attributes)
                player.setDataSource(recording)
                player.setVolume(volume, volume)
                player.setOnPreparedListener { p ->
                    if (playback === p) {
                        runCatching { p.playbackParams = p.playbackParams.setSpeed(rate.coerceIn(.45f, 1.5f)) }
                        p.start()
                    }
                }
                player.setOnCompletionListener { if (playback === it) { releaseRecording(); finishForeground() } }
                player.setOnErrorListener { p, _, _ ->
                    if (playback === p) { releaseRecording(); speak(text, settings, rate) }
                    true
                }
                foregroundAudio = true
                updateMusic()
                player.prepareAsync()
            }.isSuccess
            if (started) return true
            releaseRecording()
            finishForeground()
        }
        val voice = voices.value.firstOrNull { it.name == settings.voice } ?: voices.value.firstOrNull() ?: return false
        val engine = tts ?: return false
        engine.voice = voice
        engine.setPitch(settings.pitch.coerceIn(.55f, 1.6f))
        engine.setSpeechRate(rate.coerceIn(.45f, 1.6f))
        foregroundAudio = true
        updateMusic()
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
        }, speechId.toString()) == TextToSpeech.SUCCESS
        if (!result) finishForeground()
        return result
    }

    fun effect(cue: Cue, settings: Settings, after: (() -> Unit)? = null) {
        val sample = clips[cue]
        val volume = settings.effectsVolume.coerceIn(0f, 1f)
        if (closed || volume == 0f || cue.name in settings.mutedEffects || sample == null || sample !in loaded) {
            after?.invoke()
            return
        }
        stopForeground()
        foregroundAudio = true
        updateMusic()
        cueStream = pool.play(sample, volume, volume, 1, 0, 1f)
        val token = speechId
        handler.postDelayed({
            if (!closed && token == speechId) { finishForeground(); after?.invoke() }
        }, cue.lengthMs)
    }

    fun music(volume: Float) { musicVolume = volume.coerceIn(0f, 1f); updateMusic() }

    private fun updateMusic() {
        if (closed || music !in loaded) return
        val level = if (foregroundAudio) 0f else musicVolume * .45f
        if (level == 0f) {
            if (songStream != 0) pool.pause(songStream)
        } else if (songStream == 0) {
            songStream = pool.play(music, level, level, 0, -1, 1f)
        } else {
            pool.setVolume(songStream, level, level)
            pool.resume(songStream)
        }
    }

    private fun finishForeground() { foregroundAudio = false; updateMusic() }

    private fun releaseRecording() { playback?.release(); playback = null }

    fun stopForeground() {
        speechId++
        tts?.stop()
        releaseRecording()
        if (cueStream != 0) pool.stop(cueStream)
        cueStream = 0
        finishForeground()
    }

    override fun close() {
        closed = true
        handler.removeCallbacksAndMessages(null)
        stopForeground()
        tts?.shutdown()
        pool.release()
    }
}

