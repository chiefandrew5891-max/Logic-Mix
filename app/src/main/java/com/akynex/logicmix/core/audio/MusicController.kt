package com.akynex.logicmix.core.audio

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import com.akynex.logicmix.core.data.AudioSettings
import com.akynex.logicmix.core.data.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlin.random.Random
import kotlinx.coroutines.launch

/**
 * Application-wide background music. One ExoPlayer for the whole process, so navigation never restarts it.
 * Reacts to the existing music switch and volume, to the app going to the background, and to audio focus
 * (calls and other apps), which ExoPlayer handles itself.
 */
@Singleton
class MusicController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val scopeJobs = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val foreground = MutableStateFlow(false)
    private val splashDone = MutableStateFlow(false)
    private var fadePending = false
    private var fadeJob: Job? = null
    private var player: ExoPlayer? = null
    private var started = false
    private val prefs = context.getSharedPreferences("music_state", Context.MODE_PRIVATE)
    private val entries: List<MusicEntry> by lazy {
        MusicPlaylist.resolveEntries(MusicPlans.allNames()) { name -> context.resources.getIdentifier(name, "raw", context.packageName) }
    }

    private var plan: MusicPlan? = null
    private var scope: MusicScope = MusicScope.General
    private val activePlan: MusicPlan get() = plan ?: MusicPlans.plan(scope, entries).also { plan = it }

    /**
     * Follows the playlist of the current screen. An unchanged plan (moving between levels, menu to menu) does nothing;
     * a different one fades out, swaps the items in the same player and fades back in.
     */
    fun setScope(next: MusicScope) {
        scope = next
        val newPlan = MusicPlans.plan(next, entries)
        if (newPlan.key == plan?.key) return
        plan = newPlan
        val exo = player ?: return
        if (newPlan.entries.isEmpty()) return
        fadeJob?.cancel()
        fadeJob = this.scopeJobs.launch {
            if (exo.isPlaying) {
                val target = musicPlayerVolume(settings.audio.first().musicVolume)
                for (i in 5 downTo 0) { exo.volume = target * i / 5; delay(FADE_STEP_MS) }
            }
            loadPlan(exo, newPlan)
            val target = musicPlayerVolume(settings.audio.first().musicVolume)
            if (exo.isPlaying || exo.playWhenReady) for (i in 1..5) { exo.volume = target * i / 5; delay(FADE_STEP_MS) }
            exo.volume = target
            fadeJob = null
        }
    }

    private fun loadPlan(exo: ExoPlayer, p: MusicPlan) {
        val start = if (p.shuffle || p.entries.size > 1 && scope is MusicScope.General) {
            MusicNavigation.startIndex(p.entries.map { it.name }, prefs.getString(KEY_LAST, null), Random.Default)
        } else 0
        exo.shuffleModeEnabled = p.shuffle
        exo.setMediaItems(
            p.entries.map { MediaItem.fromUri(Uri.parse("android.resource://${context.packageName}/${it.id}")) },
            start,
            0L,
        )
        prefs.edit().putString(KEY_LAST, p.entries[start].name).apply()
        exo.prepare()
    }

    /** Whether any music_NN file is bundled; the player buttons are disabled otherwise. */
    val hasTracks: Boolean get() = entries.isNotEmpty()

    /** Idempotent; called once from Application.onCreate. */
    fun start() {
        if (started) return
        started = true
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { foreground.value = true }
            override fun onStop(owner: LifecycleOwner) { foreground.value = false }
        })
        scopeJobs.launch {
            // Nothing plays until the startup splash is over; the existing settings still decide afterwards.
            combine(settings.audio, foreground, splashDone) { audio, fg, done -> audio to (fg && done) }
                .collect { (audio, fg) -> apply(audio, fg) }
        }
    }

    /** Idempotent: opens the gate once the splash has finished; the first start then fades in. */
    fun releaseAfterSplash() {
        if (splashDone.value) return
        fadePending = true
        splashDone.value = true
    }

    /** Play/Pause is the existing music switch, so the settings screen and the player never disagree. */
    fun togglePlayback() {
        scopeJobs.launch { settings.setMusicEnabled(!settings.audio.first().musicEnabled) }
    }

    fun skipToNext() = skip(forward = true)

    fun skipToPrevious() = skip(forward = false)

    // One player and an explicit seek: the old track stops as the new one starts, so nothing overlaps.
    private fun skip(forward: Boolean) {
        if (!hasTracks) return
        scopeJobs.launch {
            if (!settings.audio.first().musicEnabled) settings.setMusicEnabled(true)
            val exo = player ?: createPlayer().also { player = it }
            val i = exo.currentMediaItemIndex
            val count = exo.mediaItemCount
            exo.seekTo(if (forward) MusicNavigation.next(i, count) else MusicNavigation.previous(i, count), 0L)
            exo.play()
        }
    }

    fun release() {
        player?.release()
        player = null
    }

    private fun apply(audio: AudioSettings, inForeground: Boolean) {
        if (!shouldPlayMusic(audio.musicEnabled, inForeground, entries.size)) {
            if (entries.isEmpty() && audio.musicEnabled && inForeground) {
                Log.i(TAG, "No music_NN files in res/raw; see AUDIO_ASSETS.md")
            }
            player?.pause()
            return
        }
        val exo = player ?: createPlayer().also { player = it }
        if (fadePending) {
            fadePending = false
            exo.volume = 0f
            exo.play()
            fadeJob = scopeJobs.launch {
                val steps = FADE_MS / FADE_STEP_MS
                for (i in 1..steps) {
                    delay(FADE_STEP_MS)
                    exo.volume = musicPlayerVolume(settings.audio.first().musicVolume) * i / steps
                }
                fadeJob = null
            }
            return
        }
        if (fadeJob?.isActive != true) exo.volume = musicPlayerVolume(audio.musicVolume)
        exo.play()
    }

    private fun createPlayer(): ExoPlayer =
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_GAME)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
            repeatMode = Player.REPEAT_MODE_ALL
            addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    activePlan.entries.getOrNull(currentMediaItemIndex)?.let { prefs.edit().putString(KEY_LAST, it.name).apply() }
                }

                override fun onPlayerError(error: PlaybackException) {
                    // A broken file is skipped; if every file is broken playback simply stays silent.
                    Log.w(TAG, "Music playback error, skipping track", error)
                    if (hasNextMediaItem()) {
                        seekToNextMediaItem()
                        prepare()
                    }
                }
            })
            loadPlan(this, activePlan)
        }

    private companion object {
        const val TAG = "MusicController"
        const val KEY_LAST = "last_track"
        const val FADE_MS = 700L
        const val FADE_STEP_MS = 35L
    }
}
