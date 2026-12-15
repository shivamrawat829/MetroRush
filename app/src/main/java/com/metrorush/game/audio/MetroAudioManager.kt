package com.metrorush.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.compose.runtime.mutableStateOf
import com.metrorush.game.R

object MetroAudioManager {
    var isMuted = mutableStateOf(false)
        private set

    private var soundPool: SoundPool? = null
    private var mediaPlayer: MediaPlayer? = null

    private var clickSoundId: Int = 0
    private var tapSoundId: Int = 0
    private var connectSoundId: Int = 0
    private var whistleSoundId: Int = 0
    private var boosterSoundId: Int = 0
    private var victorySoundId: Int = 0

    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        val appContext = context.applicationContext

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(audioAttributes)
            .build()

        soundPool?.let { pool ->
            clickSoundId = pool.load(appContext, R.raw.sfx_click, 1)
            tapSoundId = pool.load(appContext, R.raw.sfx_tap, 1)
            connectSoundId = pool.load(appContext, R.raw.sfx_connect, 1)
            whistleSoundId = pool.load(appContext, R.raw.sfx_whistle, 1)
            boosterSoundId = pool.load(appContext, R.raw.sfx_booster, 1)
            victorySoundId = pool.load(appContext, R.raw.sfx_victory, 1)
        }

        try {
            mediaPlayer = MediaPlayer.create(appContext, R.raw.music_ambient)?.apply {
                isLooping = true
                setVolume(0.22f, 0.22f)
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        isInitialized = true
    }

    fun playClick() {
        if (!isMuted.value && clickSoundId != 0) {
            soundPool?.play(clickSoundId, 0.7f, 0.7f, 1, 0, 1.0f)
        }
    }

    fun playTap() {
        if (!isMuted.value && tapSoundId != 0) {
            soundPool?.play(tapSoundId, 0.6f, 0.6f, 1, 0, 1.0f)
        }
    }

    fun playLineConnected() {
        if (!isMuted.value) {
            if (connectSoundId != 0) soundPool?.play(connectSoundId, 0.85f, 0.85f, 2, 0, 1.0f)
            if (whistleSoundId != 0) soundPool?.play(whistleSoundId, 0.6f, 0.6f, 2, 0, 1.0f)
        }
    }

    fun playBooster() {
        if (!isMuted.value && boosterSoundId != 0) {
            soundPool?.play(boosterSoundId, 0.75f, 0.75f, 1, 0, 1.0f)
        }
    }

    fun playVictory() {
        if (!isMuted.value && victorySoundId != 0) {
            soundPool?.play(victorySoundId, 0.9f, 0.9f, 3, 0, 1.0f)
        }
    }

    fun toggleMute() {
        isMuted.value = !isMuted.value
        mediaPlayer?.let { player ->
            if (isMuted.value) {
                player.setVolume(0f, 0f)
            } else {
                player.setVolume(0.22f, 0.22f)
            }
        }
    }

    fun pauseMusic() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun resumeMusic() {
        try {
            if (!isMuted.value && mediaPlayer != null && !mediaPlayer!!.isPlaying) {
                mediaPlayer?.start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun release() {
        try {
            soundPool?.release()
            soundPool = null
            mediaPlayer?.release()
            mediaPlayer = null
            isInitialized = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
