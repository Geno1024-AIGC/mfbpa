package com.geno1024.ai.mfbpa.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.geno1024.ai.mfbpa.game.AssetPackOverride
import com.geno1024.ai.mfbpa.game.GameEvent
import com.geno1024.ai.mfbpa.game.Theme
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Chiptune audio playback with runtime override-directory support.
 *
 * - Built-in SFX and BGM are synthesized on a background executor into cacheDir WAV files
 *   (never bundled as ripped audio) and played via SoundPool (SFX) and MediaPlayer (looping BGM).
 * - When [setOverrideDir] points to a folder containing `<name>.ogg`/`.wav`, those files take priority.
 * - All MediaPlayer / SoundPool calls are guarded with runCatching so audio never crashes gameplay.
 */
class SoundEngine(private val context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "mfbpa-audio-synth").apply { isDaemon = true }
    }
    private val synthDir = File(appContext.cacheDir, "audio/synth")

    private val loadedSoundIds = HashSet<Int>()
    private val loadedLock = Any()

    private class SfxEntry(
        var soundId: Int = 0,
        var path: String? = null,
    )

    private val sfxEntries = HashMap<String, SfxEntry>()
    private val lastPlayMs = HashMap<String, Long>()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val bgmGeneration = AtomicInteger(0)
    private var bgmPlayer: MediaPlayer? = null
    private var bgmPrepared = false
    private var bgmPath: String? = null
    private var currentTheme: Theme? = null
    private var bgmPausedByLifecycle = false
    private var bgmPausedByGame = false
    private var bgmSuppressedByEndState = false

    @Volatile
    private var overrideDir: File? = null

    @Volatile
    private var released = false

    var musicEnabled: Boolean = true
        set(value) {
            field = value
            applyBgmPlaybackState()
        }

    var sfxEnabled: Boolean = true

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedLock) { loadedSoundIds.add(sampleId) }
            }
        }
        for (name in SfxLibrary.sfxNames) {
            sfxEntries[name] = SfxEntry()
        }
        executor.execute { preloadAllSynthSfx() }
    }

    // ---------- Public controls ----------

    fun setOverrideDir(dir: File?) {
        val changed = overrideDir?.absolutePath != dir?.absolutePath
        overrideDir = dir
        if (changed) {
            executor.execute { syncAllSfxSources() }
            currentTheme?.let { theme ->
                // Force BGM path re-resolution for new override folder.
                bgmPath = null
                onThemeChangedInternal(theme, forceReload = true)
            }
        }
    }

    /** Re-checks override files (e.g. after user pushed new files via adb while app was backgrounded). */
    fun refreshOverrides() {
        executor.execute { syncAllSfxSources() }
        val theme = currentTheme ?: return
        val desiredBgm = resolveBgmPath(theme)
        if (desiredBgm != bgmPath) {
            onThemeChangedInternal(theme, forceReload = true)
        }
    }

    fun onThemeChanged(theme: Theme) {
        onThemeChangedInternal(theme, forceReload = false)
    }

    /** Resumes BGM after in-game dialogs (e.g. continuing a level after a Warpship ring). */
    fun resumeMusic() {
        bgmSuppressedByEndState = false
        applyBgmPlaybackState()
    }

    fun onHostPause() {
        bgmPausedByLifecycle = true
        applyBgmPlaybackState()
    }

    fun onHostResume() {
        bgmPausedByLifecycle = false
        refreshOverrides()
        applyBgmPlaybackState()
    }

    /** In-game pause menu toggle (does not re-scan override files). */
    fun setGamePaused(paused: Boolean) {
        bgmPausedByGame = paused
        applyBgmPlaybackState()
    }

    /** Stops BGM completely when leaving gameplay back to menus. */
    fun stopMusic() {
        bgmGeneration.incrementAndGet()
        bgmPath = null
        bgmPausedByGame = false
        mainHandler.post { releaseBgmPlayer() }
    }

    fun handleEvents(events: List<GameEvent>) {
        if (events.isEmpty() || released) return
        // End-state music suppression applies even when SFX are muted.
        for (event in events) {
            if (event is GameEvent.Death || event is GameEvent.Win || event is GameEvent.Warp) {
                suppressBgmForEndState()
            }
        }
        if (!sfxEnabled) return
        // Deduplicate simultaneous same-type effects in one frame (chain blasts, multi-coins).
        val seenKinds = HashSet<String>()
        for (event in events) {
            val dedupKey = when (event) {
                is GameEvent.Coin -> "coin"
                is GameEvent.Pickup -> "pickup"
                is GameEvent.Explosion -> "explosion"
                is GameEvent.Splash -> "splash"
                is GameEvent.Thud -> "thud"
                is GameEvent.CannonFired -> "cannon"
                is GameEvent.BossDamaged -> "boss_damaged"
                else -> null
            }
            if (dedupKey != null && !seenKinds.add(dedupKey)) continue
            handleEventInternal(event)
        }
    }

    fun handleEvent(event: GameEvent) {
        handleEvents(listOf(event))
    }

    fun release() {
        if (released) return
        released = true
        bgmGeneration.incrementAndGet()
        mainHandler.post {
            releaseBgmPlayer()
        }
        runCatching { soundPool.release() }
        executor.shutdownNow()
    }

    // ---------- SFX internals ----------

    private fun handleEventInternal(event: GameEvent) {
        when (event) {
            GameEvent.Step -> playThrottled(SfxLibrary.STEP, 110L)
            GameEvent.Climb -> playThrottled(SfxLibrary.CLIMB, 100L)
            is GameEvent.Push -> playThrottled(SfxLibrary.PUSH, 90L)
            is GameEvent.Thud -> playThrottled(SfxLibrary.THUD, 70L)
            is GameEvent.BombPlaced -> playThrottled(SfxLibrary.BOMB_PLACE, 40L)
            is GameEvent.LadderPlaced -> playThrottled(SfxLibrary.LADDER_PLACE, 40L)
            is GameEvent.BlockPlaced -> playThrottled(SfxLibrary.BRICK_PLACE, 40L)
            is GameEvent.Explosion -> playThrottled(SfxLibrary.EXPLODE, 80L)
            is GameEvent.Splash -> playThrottled(SfxLibrary.SPLASH, 80L)
            is GameEvent.Coin -> playThrottled(SfxLibrary.COIN, 50L)
            is GameEvent.Pickup -> playThrottled(SfxLibrary.PICKUP, 50L)
            is GameEvent.ItemSpawned -> Unit // subtle spawn: silent to avoid noise spam
            is GameEvent.CannonFired -> playThrottled(SfxLibrary.CANNON, 130L)
            is GameEvent.SwitchToggled -> playThrottled(SfxLibrary.SWITCH_TOGGLE, 80L)
            is GameEvent.SwitchFrozen -> playThrottled(SfxLibrary.SWITCH_FREEZE, 80L)
            is GameEvent.HedgehogKilled -> playThrottled(SfxLibrary.HEDGEHOG_DIE, 60L)
            is GameEvent.BossDamaged -> if (event.hpLeft <= 0) playThrottled(SfxLibrary.BOSS_DIE, 300L) else playThrottled(SfxLibrary.BOSS_HIT, 80L)
            is GameEvent.Dispelled -> playThrottled(SfxLibrary.DISPEL, 100L)
            GameEvent.Buzz -> playThrottled(SfxLibrary.BUZZ, 120L)
            is GameEvent.Death -> {
                suppressBgmForEndState()
                playThrottled(SfxLibrary.DEATH, 400L)
            }
            is GameEvent.Win -> {
                suppressBgmForEndState()
                playThrottled(SfxLibrary.WIN, 400L)
            }
            is GameEvent.Warp -> {
                suppressBgmForEndState()
                playThrottled(SfxLibrary.WARP, 400L)
            }
        }
    }

    private fun playThrottled(name: String, minIntervalMs: Long) {
        if (!sfxEnabled || released) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lastPlayMs) {
            val last = lastPlayMs[name] ?: 0L
            if (last != 0L && now - last < minIntervalMs) return
            lastPlayMs[name] = now
        }
        val entry = synchronized(sfxEntries) { sfxEntries[name] } ?: return
        val id = entry.soundId
        if (id == 0) return
        val loaded = synchronized(loadedLock) { loadedSoundIds.contains(id) }
        if (!loaded) return
        runCatching { soundPool.play(id, 1f, 1f, 1, 0, 1f) }
    }

    private fun preloadAllSynthSfx() {
        for (name in SfxLibrary.sfxNames) {
            if (released) return
            runCatching {
                ensureSynthSfxFile(name)
            }
        }
        syncAllSfxSources()
    }

    private fun ensureSynthSfxFile(name: String): File {
        synthDir.mkdirs()
        val out = File(synthDir, "sfx_$name.wav")
        if (out.isFile && out.length() > 44L) return out
        val pcm = SfxLibrary.synthSfx(name)
        val bytes = ChipSynth.toWavBytes(pcm)
        val tmp = File(synthDir, "sfx_$name.wav.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(out)) {
            out.writeBytes(bytes)
            tmp.delete()
        }
        return out
    }

    private fun desiredSfxPath(name: String): String? {
        val override = AssetPackOverride.audioFile(overrideDir, name)
        if (override != null) return override.absolutePath
        val cached = File(synthDir, "sfx_$name.wav")
        return if (cached.isFile) cached.absolutePath else null
    }

    private fun syncAllSfxSources() {
        if (released) return
        for (name in SfxLibrary.sfxNames) {
            if (released) return
            val desired = desiredSfxPath(name)
            val current = synchronized(sfxEntries) { sfxEntries[name]?.path }
            if (desired == current && current != null) continue
            if (desired != null && AssetPackOverride.audioFile(overrideDir, name) == null) {
                // Synth file not generated yet; generate now on this background thread.
                runCatching { ensureSynthSfxFile(name) }
            }
            val finalPath = desiredSfxPath(name) ?: continue
            mainHandler.post {
                if (released) return@post
                val entry = synchronized(sfxEntries) { sfxEntries[name] } ?: return@post
                if (entry.path == finalPath && entry.soundId != 0) return@post
                if (entry.soundId != 0) {
                    val oldId = entry.soundId
                    synchronized(loadedLock) { loadedSoundIds.remove(oldId) }
                    runCatching { soundPool.unload(oldId) }
                }
                val newId = runCatching { soundPool.load(finalPath, 1) }.getOrDefault(0)
                entry.soundId = newId
                entry.path = if (newId != 0) finalPath else null
            }
        }
    }

    // ---------- BGM internals ----------

    private fun onThemeChangedInternal(theme: Theme, forceReload: Boolean) {
        if (released) return
        currentTheme = theme
        bgmSuppressedByEndState = false
        val overrideFile = AssetPackOverride.audioFile(overrideDir, SfxLibrary.bgmName(theme))
        if (overrideFile != null) {
            val path = overrideFile.absolutePath
            if (forceReload || path != bgmPath) startBgmFromPath(path)
            else applyBgmPlaybackState()
            return
        }
        // Synth BGM: reuse cached file or generate asynchronously.
        val synthFile = File(synthDir, "${SfxLibrary.bgmName(theme)}.wav")
        if (synthFile.isFile && synthFile.length() > 44L) {
            val path = synthFile.absolutePath
            if (forceReload || path != bgmPath) startBgmFromPath(path) else applyBgmPlaybackState()
            return
        }
        val gen = bgmGeneration.incrementAndGet()
        executor.execute {
            val f = runCatching { ensureSynthBgmFile(theme) }.getOrNull() ?: return@execute
            if (released || gen != bgmGeneration.get()) return@execute
            mainHandler.post {
                if (released || gen != bgmGeneration.get()) return@post
                if (currentTheme != theme) return@post
                // If an override appeared in the meantime, prefer it.
                val ovr = AssetPackOverride.audioFile(overrideDir, SfxLibrary.bgmName(theme))
                startBgmFromPath(ovr?.absolutePath ?: f.absolutePath)
            }
        }
    }

    private fun ensureSynthBgmFile(theme: Theme): File {
        synthDir.mkdirs()
        val name = SfxLibrary.bgmName(theme)
        val out = File(synthDir, "$name.wav")
        if (out.isFile && out.length() > 44L) return out
        val pcm = SfxLibrary.synthBgm(theme)
        val bytes = ChipSynth.toWavBytes(pcm)
        val tmp = File(synthDir, "$name.wav.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(out)) {
            out.writeBytes(bytes)
            tmp.delete()
        }
        return out
    }

    private fun resolveBgmPath(theme: Theme): String? {
        val ovr = AssetPackOverride.audioFile(overrideDir, SfxLibrary.bgmName(theme))
        if (ovr != null) return ovr.absolutePath
        val synth = File(synthDir, "${SfxLibrary.bgmName(theme)}.wav")
        return if (synth.isFile) synth.absolutePath else null
    }

    private fun startBgmFromPath(path: String) {
        if (released) return
        bgmGeneration.incrementAndGet()
        releaseBgmPlayer()
        bgmPath = path
        bgmPrepared = false
        runCatching {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            mp.setDataSource(path)
            mp.isLooping = true
            mp.setOnPreparedListener { player ->
                if (released) return@setOnPreparedListener
                bgmPrepared = true
                applyBgmPlaybackState()
                player.setVolume(0.75f, 0.75f)
            }
            mp.setOnErrorListener { _, _, _ ->
                bgmPrepared = false
                true
            }
            mp.prepareAsync()
            bgmPlayer = mp
        }
    }

    private fun releaseBgmPlayer() {
        bgmPrepared = false
        val old = bgmPlayer
        bgmPlayer = null
        if (old != null) {
            runCatching { old.stop() }
            runCatching { old.reset() }
            runCatching { old.release() }
        }
    }

    private fun applyBgmPlaybackState() {
        if (released) return
        mainHandler.post {
            if (released) return@post
            val mp = bgmPlayer ?: return@post
            val shouldPlay = musicEnabled && !bgmPausedByLifecycle && !bgmPausedByGame && !bgmSuppressedByEndState
            runCatching {
                if (shouldPlay && bgmPrepared && !mp.isPlaying) {
                    mp.start()
                } else if (!shouldPlay && mp.isPlaying) {
                    mp.pause()
                }
            }
        }
    }

    private fun suppressBgmForEndState() {
        bgmSuppressedByEndState = true
        applyBgmPlaybackState()
    }
}
