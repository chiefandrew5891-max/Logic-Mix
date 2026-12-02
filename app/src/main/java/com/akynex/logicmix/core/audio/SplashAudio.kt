package com.akynex.logicmix.core.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.akynex.logicmix.core.data.SettingsRepository
import com.akynex.logicmix.feature.splash.SplashMotion
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * One-shot audio logo of the cold-start splash (`res/raw/vortex_revelation.m4a`, local, offline). It follows the effects
 * switch and volume. Without the file, or with effects off, [prepare] returns null and the splash stays silent.
 * Prepared first and started together with the animation so sound and picture begin on the same frame.
 * Main-thread only (ExoPlayer); decoding runs on ExoPlayer's own threads.
 */
@Singleton
class SplashAudio @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private var player: ExoPlayer? = null
    private var used = false
    private var volume = 0f
    @Volatile private var ended = false
    private var durationSec = 0f

    /** Length of the sound in seconds once it is ready to start, or null when nothing will play. */
    suspend fun prepare(): Float? {
        if (used) return null // once per process: never again after recomposition or a recreated activity
        used = true
        val id = context.resources.getIdentifier(RES_NAME, "raw", context.packageName)
        if (id == 0) { Log.i(TAG, "No $RES_NAME in res/raw; see AUDIO_ASSETS.md"); return null }
        val audio = settings.audio.first()
        volume = volumeGain(audio.effectsVolume)
        if (!audio.effectsEnabled || volume <= 0f) return null
        val exo = ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_GAME).setContentType(C.AUDIO_CONTENT_TYPE_SONIFICATION).build(),
                true,
            )
            this.volume = 0f // fades in from silence, see fadeStep
            setMediaItem(MediaItem.fromUri(Uri.parse("android.resource://${context.packageName}/$id")))
            prepare()
        }
        player = exo
        val ready = withTimeoutOrNull(READY_TIMEOUT_MS) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val l = object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY && cont.isActive) { exo.removeListener(this); cont.resume(true) }
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        Log.w(TAG, "Splash audio error", error)
                        if (cont.isActive) { exo.removeListener(this); cont.resume(false) }
                    }
                }
                exo.addListener(l)
                if (exo.playbackState == Player.STATE_READY) { exo.removeListener(l); cont.resume(true) }
                cont.invokeOnCancellation { exo.removeListener(l) }
            }
        }
        val ms = exo.duration
        if (ready != true || ms == C.TIME_UNSET || ms <= 0) { release(); return null }
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) ended = true }
            override fun onPlayerError(error: PlaybackException) { ended = true }
        })
        durationSec = ms / 1000f
        return durationSec
    }

    /**
     * Suspends until the player reports the real end of the file (or fails), at most [timeoutMs].
     * Returns true when it had to wait, false when the sound had already finished or nothing was playing.
     */
    suspend fun awaitEnd(timeoutMs: Long): Boolean {
        if (player == null || ended) return false
        withTimeoutOrNull(timeoutMs) { while (!ended && player != null) delay(20) }
        return true
    }

    fun play() { player?.play() }

    /** Applies the volume envelope (5 s fade-in, 2 s fade-out ending at 0 with the file) at the playhead; false once the sound is over. */
    fun fadeStep(): Boolean {
        val exo = player ?: return false
        val seconds = exo.currentPosition / 1000f
        exo.volume = if (ended) 0f else volume * SplashMotion.audioEnvelope(seconds, durationSec)
        return !ended
    }
    fun pause() { player?.pause() }

    fun release() {
        player?.release()
        player = null
    }

    private companion object {
        const val TAG = "SplashAudio"
        const val RES_NAME = "vortex_revelation"
        const val READY_TIMEOUT_MS = 1500L
    }
}
