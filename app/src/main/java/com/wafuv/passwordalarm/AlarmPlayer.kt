package com.wafuv.passwordalarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper

object AlarmPlayer {
    private const val PREFS = "alarm"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_URI = "uri"
    private const val PLAY_MS = 15_000L

    private var player: MediaPlayer? = null
    private var audio: AudioManager? = null
    private var prevVolume = -1
    private val handler = Handler(Looper.getMainLooper())
    private val stopRunnable = Runnable { stop() }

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

        fun build(custom: String?): MediaPlayer = MediaPlayer().apply {
            setAudioAttributes(attrs)
            if (custom != null) {
                setDataSource(app, Uri.parse(custom))
            } else {
                app.resources.openRawResourceFd(R.raw.siren).use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            }
            isLooping = true
            prepare()
        }

        val mp = try {
            build(customUri(app))
        } catch (e: Exception) {
            try { build(null) } catch (e2: Exception) { null }
        }
        if (mp == null) { restoreVolume(); return }
        player = mp
        mp.start()
        handler.removeCallbacks(stopRunnable)
        handler.postDelayed(stopRunnable, PLAY_MS)
    }

    @Synchronized
    fun stop() {
        handler.removeCallbacks(stopRunnable)
        player?.let {
            try { if (it.isPlaying) it.stop() } catch (_: Exception) {}
            it.release()
        }
        player = null
        restoreVolume()
    }

    private fun restoreVolume() {
        val am = audio ?: return
        if (prevVolume >= 0) am.setStreamVolume(AudioManager.STREAM_ALARM, prevVolume, 0)
        prevVolume = -1
    }
}
