package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.BossData
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.SignData
import com.geno1024.ai.mfbpa.game.Theme

/**
 * Programmatic level authoring helper used by the built-in 101-level campaign.
 * Produces plain [LevelData] with readable character rows (fully editable and
 * exportable as JSON like any hand-written level).
 */
class LevelBuilder(
    val id: String,
    val title: String,
    val titleZh: String,
    val theme: Theme,
    val w: Int = 24,
    val h: Int = 14,
) {
    private val g = Array(h) { CharArray(w) { '.' } }
    private val signs = mutableListOf<SignData>()
    private val hints = mutableListOf<String>()

    fun fill(ch: Char) = apply { rect(0, 0, w - 1, h - 1, ch) }

    fun rect(x0: Int, y0: Int, x1: Int, y1: Int, ch: Char) = apply {
        val ax = x0.coerceAtMost(x1)
        val bx = x0.coerceAtLeast(x1)
        val ay = y0.coerceAtMost(y1)
        val by = y0.coerceAtLeast(y1)
        for (y in ay..by) for (x in ax..bx) {
            if (x in 0 until w && y in 0 until h) g[y][x] = ch
        }
    }

    fun hline(x0: Int, x1: Int, y: Int, ch: Char = '#') = rect(x0, y, x1, y, ch)
    fun vline(x: Int, y0: Int, y1: Int, ch: Char = '#') = rect(x, y0, x, y1, ch)
    fun put(x: Int, y: Int, ch: Char) = apply { if (x in 0 until w && y in 0 until h) g[y][x] = ch }
    fun clear(x: Int, y: Int) = put(x, y, '.')

    /** Steel side walls and bottom sea/lava rows; `topRow` is first liquid row. */
    fun sea(topRow: Int = h - 2, liquid: Char = '~') = apply {
        vline(0, 0, h - 1, '=')
        vline(w - 1, 0, h - 1, '=')
        rect(1, topRow, w - 2, h - 1, liquid)
    }

    /** Grass/stone island slab: standing row is `topY - 1`. */
    fun platform(x0: Int, x1: Int, topY: Int, ch: Char = '#', thickness: Int = 1) =
        rect(x0, topY, x1, topY + thickness - 1, ch)

    /** Solid support pillar beneath a platform so nothing in that column is in free air. */
    fun columnDown(x: Int, fromY: Int, ch: Char = '#') = vline(x, fromY, h - 3, ch)

    /**
     * Descending staircase that Mario can simply walk down (no jumping).
     * Starts with a tread at `startFloorY` (Mario stands at `startFloorY - 1`)
     * and descends 1 cell per `stepWidth` columns in direction `dir` (+1 right / -1 left).
     * Returns the floor row of the last step and the x range it ends at via Triple.
     */
    fun stairsDown(
        startX: Int,
        startFloorY: Int,
        steps: Int,
        dir: Int = 1,
        stepWidth: Int = 2,
        ch: Char = '#',
        supportBelow: Boolean = true,
    ): Triple<Int, Int, Int> {
        var floorY = startFloorY
        var lastX = startX
        for (s in 0 until steps) {
            val x0 = startX + s * stepWidth * dir
            val x1 = x0 + dir * (stepWidth - 1)
            val a = minOf(x0, x1)
            val b = maxOf(x0, x1)
            platform(a, b, floorY, ch, if (supportBelow) 1 else 1)
            if (supportBelow) {
                for (x in a..b) columnDown(x, floorY, ch)
            }
            lastX = if (dir > 0) b else a
            floorY += 1
        }
        return Triple(lastX, floorY - 1, floorY - 1)
    }

    /** Vertical ladder shaft from bottom standing cell `(x, bottomStandingY)` up to `(x, topStandingY)`. */
    fun ladderShaft(x: Int, topStandingY: Int, bottomStandingY: Int) =
        vline(x, topStandingY, bottomStandingY, 'H')

    /**
     * Side-attached ladder in column [lx] (immediately adjacent to a platform edge)
     * from its top rung at the platform's standing row (`platformTopY - 1`) down to the
     * lower floor's standing row (`lowerFloorY - 1`). Lower floor must support `(lx, lowerFloorY)`.
     * Mario climbs up and steps sideways onto the platform with zero head-bump or air-hang.
     */
    fun ladderBesideLedge(lx: Int, platformTopY: Int, lowerFloorY: Int, ch: Char = 'H') =
        vline(lx, platformTopY - 1, lowerFloorY - 1, ch)

    fun sign(x: Int, y: Int, textZh: String, textEn: String = textZh) = apply {
        signs += SignData(x = x, y = y, text = textEn, textZh = textZh)
    }

    fun hint(text: String) = apply { hints += text }

    fun build(
        bombs: Int = 0,
        ladders: Int = 0,
        bricks: Int = 0,
        requiredCoins: Int = 0,
        noBombTargets: Boolean = false,
        gatesOpen: Boolean = false,
        cannonPeriodTicks: Int = 160,
        timeLimitSec: Int = 0,
        warpTo: String? = null,
        warpUnlocks: String? = null,
        boss: BossData? = null,
    ): LevelData {
        val rows = g.map { String(it).padEnd(w, '.') }
        return LevelData(
            id = id,
            title = title,
            titleZh = titleZh,
            theme = theme,
            rows = rows,
            bombs = bombs,
            ladders = ladders,
            bricks = bricks,
            requiredCoins = requiredCoins,
            noBombTargets = noBombTargets,
            gatesOpen = gatesOpen,
            cannonPeriodTicks = cannonPeriodTicks,
            timeLimitSec = timeLimitSec,
            warpTo = warpTo,
            warpUnlocks = warpUnlocks,
            boss = boss,
            signs = signs.toList(),
            hints = hints.toList(),
        )
    }
}
