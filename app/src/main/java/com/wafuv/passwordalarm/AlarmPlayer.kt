package com.wafuv.passwordalarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread

object AlarmPlayer {
    private const val PREFS = "alarm"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_URI = "uri"
    private const val SIREN_DURATION_MS = 15_000L

    private class Clip(val player: MediaPlayer, val requestedUri: String?, val builtIn: Boolean) {
        var ready = false
    }

    private val worker by lazy {
        val thread = HandlerThread("AlarmAudio").apply { start() }
        Handler(thread.looper)
    }
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    // Playback and preparation state belongs to the audio thread.
    private var prepared: Clip? = null
    private var active: Clip? = null
    private var startPending = false
    private var audio: AudioManager? = null
    private var previousVolume = 0
    private var sirenTimeout: Runnable? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        if (isEnabled(context) == enabled) return
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            warmUp(context)
        } else {
            val app = context.applicationContext
            worker.post {
                if (!isEnabled(app)) {
                    startPending = false
                    finishPlayback()
                    discardPrepared()
                }
            }
        }
    }

    fun customUri(context: Context): String? = prefs(context).getString(KEY_URI, null)

    fun setCustomUri(context: Context, uri: String?) {
        prefs(context).edit().putString(KEY_URI, uri).apply()
        warmUp(context)
    }

    fun warmUp(context: Context) {
        val app = context.applicationContext
        worker.post {
            if (isEnabled(app) && active == null) prepareSelected(app)
        }
    }

    fun start(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        worker.post {
            if ((!force && !isEnabled(app)) || active != null || startPending) return@post
            startPending = true
            prepareSelected(app)
        }
    }

    fun stop(context: Context) {
        val app = context.applicationContext
        worker.post {
            startPending = false
            finishAndWarmUp(app)
        }
    }

    private fun prepareSelected(app: Context) {
        val uri = customUri(app)
        val cached = prepared
        if (cached != null && cached.requestedUri == uri) {
            if (startPending && cached.ready) play(app, cached)
            return
        }
        discardPrepared()
        prepare(app, uri, builtIn = uri == null)
    }

    private fun prepare(app: Context, requestedUri: String?, builtIn: Boolean) {
        val clip = Clip(MediaPlayer(), requestedUri, builtIn)
        prepared = clip
        try {
            clip.player.setAudioAttributes(attributes)
            clip.player.setOnPreparedListener {
                if (prepared === clip) {
                    clip.ready = true
                    if (startPending) prepareSelected(app)
                }
            }
            clip.player.setOnCompletionListener {
                if (active === clip) finishAndWarmUp(app)
            }
            clip.player.setOnErrorListener { _, _, _ ->
                when {
                    prepared === clip -> preparationFailed(app, clip)
                    active === clip -> finishAndWarmUp(app)
                }
                true
            }
            if (builtIn) {
                app.resources.openRawResourceFd(R.raw.siren).use {
                    clip.player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            } else {
                clip.player.setDataSource(app, Uri.parse(checkNotNull(requestedUri)))
            }
            clip.player.prepareAsync()
        } catch (_: Exception) {
            preparationFailed(app, clip)
        }
    }

    private fun preparationFailed(app: Context, clip: Clip) {
        discardPrepared()
        if (clip.builtIn) {
            startPending = false
        } else {
            prepare(app, clip.requestedUri, builtIn = true)
        }
    }

    private fun play(app: Context, clip: Clip) {
        startPending = false
        prepared = null
        active = clip
        try {
            raiseAlarmVolume(app)

            clip.player.isLooping = clip.builtIn
            clip.player.start()
            if (clip.builtIn) {
                val timeout = Runnable { if (active === clip) finishAndWarmUp(app) }
                sirenTimeout = timeout
                worker.postDelayed(timeout, SIREN_DURATION_MS)
            }
        } catch (_: RuntimeException) {
            finishPlayback()
        }
    }

    private fun raiseAlarmVolume(app: Context) {
        val manager = app.getSystemService(AudioManager::class.java) ?: return
        val current = manager.getStreamVolume(AudioManager.STREAM_ALARM)
        val maximum = manager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        if (current == maximum) return
        try {
            manager.setStreamVolume(AudioManager.STREAM_ALARM, maximum, 0)
            previousVolume = current
            audio = manager
        } catch (_: SecurityException) {
            // Play at the current volume if Android blocks the change.
        }
    }

    private fun finishAndWarmUp(app: Context) {
        finishPlayback()
        if (isEnabled(app)) prepareSelected(app)
    }

    private fun finishPlayback() {
        sirenTimeout?.let { worker.removeCallbacks(it) }
        sirenTimeout = null
        val clip = active
        active = null
        clip?.player?.release()
        val manager = audio
        audio = null
        try {
            manager?.setStreamVolume(AudioManager.STREAM_ALARM, previousVolume, 0)
        } catch (_: SecurityException) {
            // The system can reject changes to the alarm stream.
        }
    }

    private fun discardPrepared() {
        val clip = prepared
        prepared = null
        clip?.player?.release()
    }
}
