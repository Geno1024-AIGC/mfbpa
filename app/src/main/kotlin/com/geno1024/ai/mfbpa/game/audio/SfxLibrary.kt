package com.geno1024.ai.mfbpa.game.audio

import com.geno1024.ai.mfbpa.game.Theme
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Predefined SFX and BGM compositions. All original (no Nintendo/Softendo assets).
 * Keys match GameEvent mapping in SoundEngine and AssetPackOverride naming.
 */
object SfxLibrary {
    // SFX names
    const val STEP = "step"
    const val CLIMB = "climb"
    const val PUSH = "push"
    const val THUD = "thud"
    const val BOMB_PLACE = "bomb_place"
    const val LADDER_PLACE = "ladder_place"
    const val BRICK_PLACE = "brick_place"
    const val EXPLODE = "explode"
    const val SPLASH = "splash"
    const val COIN = "coin"
    const val PICKUP = "pickup"
    const val CANNON = "cannon"
    const val SWITCH_TOGGLE = "switch_toggle"
    const val SWITCH_FREEZE = "switch_freeze"
    const val HEDGEHOG_DIE = "hedgehog_die"
    const val BOSS_HIT = "boss_hit"
    const val BOSS_DIE = "boss_die"
    const val DISPEL = "dispel"
    const val BUZZ = "buzz"
    const val DEATH = "death"
    const val WIN = "win"
    const val WARP = "warp"

    val sfxNames: List<String> = listOf(
        STEP, CLIMB, PUSH, THUD, BOMB_PLACE, LADDER_PLACE, BRICK_PLACE,
        EXPLODE, SPLASH, COIN, PICKUP, CANNON, SWITCH_TOGGLE, SWITCH_FREEZE,
        HEDGEHOG_DIE, BOSS_HIT, BOSS_DIE, DISPEL, BUZZ, DEATH, WIN, WARP,
    )

    fun bgmName(theme: Theme): String = "bgm_${theme.name.lowercase()}"
    val bgmNames: List<String> = Theme.entries.map { bgmName(it) }

    fun synthSfx(name: String): ShortArray = when (name) {
        STEP -> step()
        CLIMB -> climb()
        PUSH -> push()
        THUD -> thud()
        BOMB_PLACE -> bombPlace()
        LADDER_PLACE -> ladderPlace()
        BRICK_PLACE -> brickPlace()
        EXPLODE -> explode()
        SPLASH -> splash()
        COIN -> coin()
        PICKUP -> pickup()
        CANNON -> cannon()
        SWITCH_TOGGLE -> switchToggle()
        SWITCH_FREEZE -> switchFreeze()
        HEDGEHOG_DIE -> hedgehogDie()
        BOSS_HIT -> bossHit()
        BOSS_DIE, DISPEL -> bossDie()
        BUZZ -> buzz()
        DEATH -> death()
        WIN -> win()
        WARP -> warp()
        else -> ChipSynth.silence(60)
    }

    fun synthBgm(theme: Theme): ShortArray = when (theme) {
        Theme.GRASS -> bgmGrass()
        Theme.ICE -> bgmIce()
        Theme.SKY -> bgmSky()
        Theme.LAVA -> bgmLava()
        Theme.CASTLE -> bgmCastle()
        Theme.SHIP -> bgmShip()
    }

    // ---- SFX ----

    private fun step(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(180f, 18, ChipSynth.Wave.NOISE, 0.18f, 1, 4, 8),
        ChipSynth.tone(90f, 12, ChipSynth.Wave.SQUARE_25, 0.08f, 1, 4, 6),
    ), tailSilenceMs = 10)

    private fun climb(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(420f, 40, ChipSynth.Wave.SQUARE_25, 0.20f, 2, 8, 18),
        ChipSynth.tone(560f, 35, ChipSynth.Wave.SQUARE_25, 0.16f, 2, 8, 18),
    ), tailSilenceMs = 10)

    private fun push(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(90f, 90, ChipSynth.Wave.NOISE, 0.28f, 2, 30, 30),
        ChipSynth.tone(70f, 70, ChipSynth.Wave.SQUARE_50, 0.10f, 2, 20, 30),
    ), tailSilenceMs = 10)

    private fun thud(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(120f, 60, ChipSynth.Wave.SQUARE_50, 0.35f, 1, 18, 28),
        ChipSynth.tone(60f, 80, ChipSynth.Wave.TRIANGLE, 0.25f, 1, 20, 40),
    ), tailSilenceMs = 20)

    private fun bombPlace(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(880f, 35, ChipSynth.Wave.SQUARE_25, 0.22f, 1, 8, 12),
        ChipSynth.rest(30),
        ChipSynth.tone(660f, 55, ChipSynth.Wave.SQUARE_25, 0.18f, 1, 10, 22),
    ), tailSilenceMs = 10)

    private fun ladderPlace(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(520f, 40, ChipSynth.Wave.SQUARE_25, 0.22f, 1, 8, 10),
        ChipSynth.tone(780f, 40, ChipSynth.Wave.SQUARE_25, 0.22f, 1, 8, 14),
        ChipSynth.tone(620f, 50, ChipSynth.Wave.SQUARE_25, 0.18f, 1, 10, 18),
    ), tailSilenceMs = 10)

    private fun brickPlace(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(240f, 28, ChipSynth.Wave.NOISE, 0.28f, 1, 6, 10),
        ChipSynth.tone(440f, 45, ChipSynth.Wave.SQUARE_50, 0.20f, 1, 10, 20),
        ChipSynth.tone(320f, 30, ChipSynth.Wave.TRIANGLE, 0.16f, 1, 8, 14),
    ), tailSilenceMs = 10)

    private fun explode(): ShortArray {
        val boom = ChipSynth.synthNotes(listOf(
            ChipSynth.tone(90f, 120, ChipSynth.Wave.NOISE, 0.75f, 1, 30, 60),
            ChipSynth.tone(55f, 220, ChipSynth.Wave.NOISE, 0.55f, 1, 60, 120),
            ChipSynth.tone(45f, 260, ChipSynth.Wave.SQUARE_50, 0.25f, 1, 80, 160),
        ), tailSilenceMs = 40)
        // add a low thump
        val thump = ChipSynth.synthNotes(listOf(
            ChipSynth.tone(70f, 80, ChipSynth.Wave.TRIANGLE, 0.45f, 1, 20, 50),
            ChipSynth.tone(40f, 180, ChipSynth.Wave.TRIANGLE, 0.25f, 1, 40, 120),
        ), tailSilenceMs = 40)
        return ChipSynth.mixTracks(listOf(boom, thump), 0.85f)
    }

    private fun splash(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(600f, 40, ChipSynth.Wave.NOISE, 0.25f, 1, 10, 20),
        ChipSynth.tone(420f, 70, ChipSynth.Wave.NOISE, 0.30f, 1, 20, 30),
        ChipSynth.tone(260f, 90, ChipSynth.Wave.NOISE, 0.24f, 1, 30, 45),
        ChipSynth.tone(160f, 120, ChipSynth.Wave.TRIANGLE, 0.16f, 2, 30, 70),
    ), tailSilenceMs = 30)

    private fun coin(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(988f, 70, ChipSynth.Wave.SQUARE_25, 0.35f, 1, 10, 20),
        ChipSynth.tone(1319f, 160, ChipSynth.Wave.SQUARE_25, 0.32f, 1, 20, 70),
    ), tailSilenceMs = 20)

    private fun pickup(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(660f, 55, ChipSynth.Wave.SQUARE_25, 0.28f, 1, 8, 14),
        ChipSynth.tone(880f, 55, ChipSynth.Wave.SQUARE_25, 0.28f, 1, 8, 14),
        ChipSynth.tone(1320f, 120, ChipSynth.Wave.SQUARE_25, 0.26f, 1, 14, 50),
    ), tailSilenceMs = 20)

    private fun cannon(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(160f, 35, ChipSynth.Wave.NOISE, 0.45f, 1, 8, 16),
        ChipSynth.tone(90f, 70, ChipSynth.Wave.SQUARE_50, 0.28f, 1, 12, 40),
    ), tailSilenceMs = 15)

    private fun switchToggle(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(900f, 25, ChipSynth.Wave.SQUARE_12, 0.25f, 1, 6, 8),
        ChipSynth.tone(500f, 45, ChipSynth.Wave.SQUARE_25, 0.22f, 1, 10, 18),
        ChipSynth.tone(760f, 35, ChipSynth.Wave.TRIANGLE, 0.16f, 1, 8, 14),
    ), tailSilenceMs = 10)

    private fun switchFreeze(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(220f, 50, ChipSynth.Wave.SAW, 0.20f, 1, 10, 10),
        ChipSynth.tone(140f, 90, ChipSynth.Wave.NOISE, 0.22f, 1, 20, 40),
        ChipSynth.tone(110f, 120, ChipSynth.Wave.SQUARE_50, 0.15f, 1, 20, 60),
    ), tailSilenceMs = 20)

    private fun hedgehogDie(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(880f, 30, ChipSynth.Wave.SQUARE_25, 0.22f, 1, 6, 8),
        ChipSynth.tone(660f, 40, ChipSynth.Wave.SQUARE_25, 0.20f, 1, 8, 12),
        ChipSynth.tone(440f, 60, ChipSynth.Wave.SQUARE_50, 0.18f, 1, 10, 24),
        ChipSynth.tone(220f, 100, ChipSynth.Wave.TRIANGLE, 0.16f, 1, 16, 50),
    ), tailSilenceMs = 20)

    private fun bossHit(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(120f, 60, ChipSynth.Wave.NOISE, 0.45f, 1, 10, 24),
        ChipSynth.tone(220f, 50, ChipSynth.Wave.SQUARE_50, 0.30f, 1, 8, 20),
        ChipSynth.tone(160f, 90, ChipSynth.Wave.SAW, 0.20f, 1, 20, 40),
    ), tailSilenceMs = 20)

    private fun bossDie(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(660f, 90, ChipSynth.Wave.SQUARE_25, 0.28f, 1, 10, 20),
        ChipSynth.tone(523f, 90, ChipSynth.Wave.SQUARE_25, 0.28f, 1, 10, 20),
        ChipSynth.tone(392f, 90, ChipSynth.Wave.SQUARE_25, 0.28f, 1, 10, 20),
        ChipSynth.tone(330f, 120, ChipSynth.Wave.SQUARE_50, 0.30f, 1, 14, 30),
        ChipSynth.tone(262f, 160, ChipSynth.Wave.TRIANGLE, 0.30f, 1, 18, 60),
        ChipSynth.tone(196f, 260, ChipSynth.Wave.TRIANGLE, 0.26f, 1, 30, 120),
        ChipSynth.tone(131f, 360, ChipSynth.Wave.SAW, 0.18f, 1, 40, 180),
    ), tailSilenceMs = 40)

    private fun buzz(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(110f, 150, ChipSynth.Wave.SQUARE_50, 0.24f, 2, 10, 30),
    ), tailSilenceMs = 10)

    private fun death(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(523f, 100, ChipSynth.Wave.SQUARE_25, 0.28f, 2, 10, 20),
        ChipSynth.tone(494f, 100, ChipSynth.Wave.SQUARE_25, 0.27f, 2, 10, 20),
        ChipSynth.tone(440f, 100, ChipSynth.Wave.SQUARE_25, 0.26f, 2, 10, 20),
        ChipSynth.tone(392f, 120, ChipSynth.Wave.SQUARE_25, 0.25f, 2, 12, 30),
        ChipSynth.tone(330f, 140, ChipSynth.Wave.SQUARE_50, 0.24f, 2, 14, 40),
        ChipSynth.tone(262f, 180, ChipSynth.Wave.SQUARE_50, 0.22f, 2, 20, 60),
        ChipSynth.tone(196f, 260, ChipSynth.Wave.TRIANGLE, 0.22f, 2, 30, 120),
    ), tailSilenceMs = 40)

    private fun win(): ShortArray = ChipSynth.synthNotes(listOf(
        ChipSynth.tone(523f, 120, ChipSynth.Wave.SQUARE_25, 0.28f, 2, 10, 20),
        ChipSynth.tone(659f, 120, ChipSynth.Wave.SQUARE_25, 0.28f, 2, 10, 20),
        ChipSynth.tone(784f, 120, ChipSynth.Wave.SQUARE_25, 0.30f, 2, 10, 20),
        ChipSynth.tone(1047f, 220, ChipSynth.Wave.SQUARE_25, 0.30f, 2, 20, 50),
        ChipSynth.rest(40),
        ChipSynth.tone(784f, 100, ChipSynth.Wave.SQUARE_25, 0.24f, 2, 10, 20),
        ChipSynth.tone(1047f, 360, ChipSynth.Wave.SQUARE_25, 0.30f, 2, 30, 120),
    ), tailSilenceMs = 50)

    private fun warp(): ShortArray {
        val notes = ArrayList<ChipSynth.Note>(40)
        var f = 220f
        while (f < 1760f) {
            notes += ChipSynth.tone(f, 35, ChipSynth.Wave.SQUARE_25, 0.18f, 1, 6, 8)
            notes += ChipSynth.tone(f * 1.5f, 25, ChipSynth.Wave.TRIANGLE, 0.10f, 1, 6, 8)
            f *= 1.12f
        }
        notes += ChipSynth.tone(1760f, 180, ChipSynth.Wave.SQUARE_25, 0.22f, 2, 20, 80)
        return ChipSynth.synthNotes(notes, tailSilenceMs = 30)
    }

    // ---- BGM ----
    // Each BGM is a simple 2-track chiptune (melody + bass) mixed together.
    // We keep lengths ~8-16s and smooth loop ends.

    private fun bgmGrass(): ShortArray {
        // C major, cheerful
        val m = listOf(
            n(523,120), n(659,120), n(784,120), n(659,120), n(523,240), n(587,120), n(659,240),
            n(392,120), n(523,120), n(659,120), n(784,240), n(659,120), n(587,120), n(523,240),
            n(440,120), n(523,120), n(659,120), n(587,120), n(523,120), n(494,120), n(523,240),
            n(659,120), n(784,120), n(880,120), n(784,120), n(659,120), n(587,120), n(523,360),
        )
        val b = listOf(
            b(131,240), b(165,240), b(196,240), b(165,240),
            b(131,240), b(147,240), b(165,480),
            b(110,240), b(131,240), b(165,240), b(147,240),
            b(131,240), b(165,240), b(131,480),
        )
        return makeBgm(m, b, 140, ChipSynth.Wave.SQUARE_25, ChipSynth.Wave.TRIANGLE, 0.28f, 0.22f)
    }

    private fun bgmIce(): ShortArray {
        // D major, crystalline slow arpeggio
        val m = listOf(
            n(587,180), n(740,180), n(880,180), n(1175,240), n(880,180), n(740,180),
            n(659,180), n(831,180), n(988,180), n(1319,240), n(988,180), n(831,180),
            n(587,180), n(740,180), n(880,180), n(988,180), n(880,180), n(740,180), n(587,360),
            n(494,180), n(587,180), n(740,180), n(880,360), n(740,180), n(587,360),
        )
        val b = listOf(
            b(147,360), b(185,360), b(220,360), b(185,360),
            b(165,360), b(208,360), b(247,360), b(208,360),
            b(147,360), b(185,360), b(220,720),
            b(123,360), b(147,360), b(185,720),
        )
        return makeBgm(m, b, 150, ChipSynth.Wave.TRIANGLE, ChipSynth.Wave.TRIANGLE, 0.24f, 0.20f)
    }

    private fun bgmSky(): ShortArray {
        // Pentatonic airy
        val m = listOf(
            n(784,150), n(880,150), n(1047,300), n(880,150), n(784,150), n(659,300),
            n(587,150), n(659,150), n(784,300), n(659,150), n(587,150), n(523,300),
            n(659,150), n(784,150), n(880,150), n(1047,150), n(880,150), n(784,300),
            n(659,150), n(587,150), n(523,150), n(587,150), n(659,450),
        )
        val b = listOf(
            b(196,300), b(262,300), b(220,300), b(165,300),
            b(147,300), b(196,300), b(175,300), b(131,300),
            b(196,300), b(220,300), b(262,300), b(196,300),
            b(165,300), b(147,300), b(131,600),
        )
        return makeBgm(m, b, 150, ChipSynth.Wave.SQUARE_25, ChipSynth.Wave.TRIANGLE, 0.24f, 0.20f)
    }

    private fun bgmLava(): ShortArray {
        // Minor, urgent
        val m = listOf(
            n(440,100), n(466,100), n(440,100), n(349,100), n(440,200), n(523,100), n(466,100),
            n(440,100), n(349,100), n(330,100), n(349,100), n(440,300),
            n(523,100), n(494,100), n(440,100), n(466,100), n(440,100), n(349,100), n(330,200),
            n(349,100), n(440,100), n(466,100), n(440,100), n(349,100), n(330,100), n(294,300),
        )
        val b = listOf(
            b(110,200), b(110,200), b(87,200), b(110,200),
            b(110,200), b(131,200), b(110,400),
            b(131,200), b(110,200), b(87,200), b(82,200),
            b(87,200), b(110,200), b(73,400),
        )
        return makeBgm(m, b, 120, ChipSynth.Wave.SQUARE_25, ChipSynth.Wave.SAW, 0.26f, 0.18f)
    }

    private fun bgmCastle(): ShortArray {
        // Ominous minor, low
        val m = listOf(
            n(220,200), n(262,200), n(247,200), n(208,400),
            n(233,200), n(220,200), n(196,200), n(208,400),
            n(262,200), n(247,200), n(233,200), n(220,200), n(208,200), n(196,400),
            n(175,200), n(196,200), n(208,200), n(196,200), n(175,400),
        )
        val b = listOf(
            b(55,400), b(65,400), b(58,400), b(52,400),
            b(65,400), b(58,400), b(55,400), b(49,400),
            b(44,400), b(52,400), b(55,800),
        )
        return makeBgm(m, b, 170, ChipSynth.Wave.SQUARE_50, ChipSynth.Wave.TRIANGLE, 0.24f, 0.22f)
    }

    private fun bgmShip(): ShortArray {
        // Fast electronic pulse
        val m = listOf(
            n(659,90), n(784,90), n(988,90), n(784,90), n(659,90), n(784,90), n(988,180),
            n(587,90), n(740,90), n(880,90), n(740,90), n(587,90), n(740,90), n(880,180),
            n(659,90), n(784,90), n(988,90), n(1047,90), n(988,90), n(784,90), n(659,180),
            n(523,90), n(659,90), n(784,90), n(659,90), n(523,270),
        )
        val b = listOf(
            b(165,180), b(165,180), b(196,180), b(196,180),
            b(147,180), b(147,180), b(185,180), b(185,180),
            b(165,180), b(165,180), b(196,180), b(196,180),
            b(131,180), b(131,180), b(165,360),
        )
        return makeBgm(m, b, 110, ChipSynth.Wave.SQUARE_12, ChipSynth.Wave.TRIANGLE, 0.24f, 0.20f)
    }

    // Note helpers for BGM
    private fun n(freq: Int, ms: Int): ChipSynth.Note =
        ChipSynth.tone(freq.toFloat(), ms, ChipSynth.Wave.SQUARE_25, 0.55f, 4, 18, 22)

    private fun b(freq: Int, ms: Int): ChipSynth.Note =
        ChipSynth.tone(freq.toFloat(), ms, ChipSynth.Wave.TRIANGLE, 0.60f, 4, 20, 24)

    private fun makeBgm(
        melody: List<ChipSynth.Note>,
        bass: List<ChipSynth.Note>,
        bpmHint: Int,
        melodyWave: ChipSynth.Wave,
        bassWave: ChipSynth.Wave,
        melodyVol: Float,
        bassVol: Float,
    ): ShortArray {
        val melNotes = melody.map { it.copy(wave = melodyWave, volume = melodyVol) }
        val bassNotes = bass.map { it.copy(wave = bassWave, volume = bassVol) }
        // Make bass loop to roughly match melody length by repeating
        val melPcm = ChipSynth.render(melNotes, tailSilenceMs = 20)
        var bassPcm = ChipSynth.render(bassNotes, tailSilenceMs = 20)
        if (bassPcm.size < melPcm.size) {
            val reps = (melPcm.size / max(1, bassPcm.size)) + 1
            bassPcm = ChipSynth.concat(List(reps) { ChipSynth.render(bassNotes, tailSilenceMs = 0) })
        }
        // Trim/pad bass to melody length
        val bassTrimmed = ShortArray(melPcm.size)
        for (i in bassTrimmed.indices) bassTrimmed[i] = bassPcm[i % bassPcm.size]
        // add light percussion noise ticks
        val perc = makePercussion(melPcm.size, bpmHint)
        val mixed = ChipSynth.mixTracks(listOf(melPcm, bassTrimmed, perc), 0.72f)
        // Repeat phrase once before loop smoothing for a fuller ~5-12s loop with one seam.
        val looped = ChipSynth.concat(listOf(mixed, mixed))
        ChipSynth.smoothLoop(looped, 220)
        return looped
    }

    private fun makePercussion(totalSamples: Int, bpmHint: Int): ShortArray {
        val out = ShortArray(totalSamples)
        val intervalMs = max(100, (60000 / max(60, bpmHint)) / 2) // eighth-ish
        val interval = max(1, intervalMs * ChipSynth.SAMPLE_RATE / 1000)
        val tickLen = min(totalSamples, ChipSynth.SAMPLE_RATE / 100) // 10ms
        var pos = 0
        var beat = 0
        while (pos < totalSamples) {
            val vol = if (beat % 2 == 0) 0.10f else 0.06f
            val freq = if (beat % 4 == 0) 1800f else 1200f
            // simple noise burst
            var seed = (pos * 1103515245L + 12345L) and 0x7fffffff
            for (i in 0 until tickLen) {
                val idx = pos + i
                if (idx >= totalSamples) break
                seed = (seed * 1103515245L + 12345L) and 0x7fffffff
                val noise = ((seed shr 16) / 32768f - 1f)
                val env = 1f - i.toFloat() / tickLen
                val v = (noise * env * vol * 32767f).roundToInt()
                val cur = out[idx].toInt()
                out[idx] = (cur + v).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            pos += interval
            beat++
        }
        return out
    }
}
