package com.wafuv.passwordalarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri

object AlarmPlayer {
    private const val PREFS = "alarm"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_URI = "uri"

    private var player: MediaPlayer? = null
    private var audio: AudioManager? = null
    private var prevVolume = -1

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(c: Context) = prefs(c).getBoolean(KEY_ENABLED, false)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_ENABLED, v).apply()
    fun customUri(c: Context): String? = prefs(c).getString(KEY_URI, null)
    fun setCustomUri(c: Context, uri: String?) = prefs(c).edit().putString(KEY_URI, uri).apply()

    @Synchronized
    fun start(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        if (!force && !isEnabled(app)) return
        if (player != null) return

        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio = am
        prevVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        fun build(custom: String?): MediaPlayer? {
            val candidate = MediaPlayer()
            return try {
                candidate.setAudioAttributes(attrs)
                if (custom != null) {
                    candidate.setDataSource(app, Uri.parse(custom))
                } else {
                    app.resources.openRawResourceFd(R.raw.siren).use {
                        candidate.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                }
                candidate.prepare()
                candidate
            } catch (_: Exception) {
                candidate.release()
                null
            }
        }

        val custom = customUri(app)
        val mp = custom?.let { build(it) } ?: build(null)
        if (mp == null) {
            restoreVolume()
            return
        }
        mp.setOnCompletionListener { finishPlayback(it) }
        mp.setOnErrorListener { failedPlayer, _, _ ->
            finishPlayback(failedPlayer)
            true
        }
        player = mp
        try {
            mp.start()
        } catch (_: IllegalStateException) {
            stop()
        }
    }

    @Synchronized
    private fun finishPlayback(finishedPlayer: MediaPlayer) {
        if (player === finishedPlayer) stop()
    }

    @Synchronized
    fun stop() {
        val activePlayer = player
        player = null
        activePlayer?.release()
        restoreVolume()
    }

    private fun restoreVolume() {
        val am = audio ?: return
        if (prevVolume >= 0) am.setStreamVolume(AudioManager.STREAM_ALARM, prevVolume, 0)
        prevVolume = -1
        audio = null
    }
}
