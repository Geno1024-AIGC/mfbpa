package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.BossData
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

internal fun lb(
    id: String,
    title: String,
    titleZh: String,
    theme: Theme,
    w: Int = 24,
    h: Int = 14,
): LevelBuilder = LevelBuilder(id, title, titleZh, theme, w, h)

internal fun LevelBuilder.finish(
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
): LevelData = build(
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
)

/** Side steel walls, steel bedrock row h-1 and liquid rows above it. */
internal fun LevelBuilder.seaWalls(liquid: Char = '~', liquidTop: Int = h - 3): LevelBuilder {
    vline(0, 0, h - 1, '=')
    vline(w - 1, 0, h - 1, '=')
    hline(0, w - 1, h - 1, '=')
    rect(1, liquidTop, w - 2, h - 2, liquid)
    return this
}

/** Pier whose top block row is `standY + 1` (Mario stands at row `standY`), solid down to bedrock. */
internal fun LevelBuilder.pier(x0: Int, x1: Int, standY: Int = 10, ch: Char = '#'): LevelBuilder =
    rect(x0, standY + 1, x1, h - 1, ch)

/** Elevated platform whose standing row is `standY` (top solid row `standY + 1`). */
internal fun LevelBuilder.ledge(x0: Int, x1: Int, standY: Int, ch: Char = '#', thick: Int = 1): LevelBuilder =
    rect(x0, standY + 1, x1, standY + thick, ch)

/** Ladder rungs at column `lx` from `topStandY` down to `bottomStandY`. */
internal fun LevelBuilder.rungs(lx: Int, topStandY: Int, bottomStandY: Int): LevelBuilder =
    vline(lx, topStandY, bottomStandY, 'H')

/** Recessed liquid bay in a floor standing at `floorTopY - 1`; air at `floorTopY` for flush bricks. */
internal fun LevelBuilder.moat(x0: Int, x1: Int, floorTopY: Int = 11, liquid: Char = '~'): LevelBuilder {
    rect(x0, floorTopY, x1, floorTopY, '.')
    rect(x0, floorTopY + 1, x1, h - 2, liquid)
    hline(x0, x1, h - 1, '=')
    return this
}

internal fun LevelBuilder.borderWalls(liquid: Char = '~', topRow: Int = h - 2): LevelBuilder =
    seaWalls(liquid, topRow)

internal fun LevelBuilder.solidFloor(y: Int = h - 3, ch: Char = '#'): LevelBuilder {
    hline(1, w - 2, y, ch)
    return this
}

internal fun LevelBuilder.spawn(x: Int, y: Int): LevelBuilder = put(x, y, 'P')
internal fun LevelBuilder.wood(x: Int, y: Int): LevelBuilder = put(x, y, 'W')
internal fun LevelBuilder.crate(x: Int, y: Int): LevelBuilder = put(x, y, 'B')
internal fun LevelBuilder.iron(x: Int, y: Int): LevelBuilder = put(x, y, 'I')
internal fun LevelBuilder.ice(x: Int, y: Int): LevelBuilder = put(x, y, 'C')
internal fun LevelBuilder.coin(x: Int, y: Int): LevelBuilder = put(x, y, '*')
internal fun LevelBuilder.ring(x: Int, y: Int): LevelBuilder = put(x, y, 'O')
internal fun LevelBuilder.ladder(x: Int, y: Int): LevelBuilder = put(x, y, 'H')
internal fun LevelBuilder.hedgehog(x: Int, y: Int): LevelBuilder = put(x, y, '^')
internal fun LevelBuilder.cannonL(x: Int, y: Int): LevelBuilder = put(x, y, '<')
internal fun LevelBuilder.cannonR(x: Int, y: Int): LevelBuilder = put(x, y, '>')
internal fun LevelBuilder.switch(x: Int, y: Int): LevelBuilder = put(x, y, 's')
internal fun LevelBuilder.gate(x: Int, y: Int): LevelBuilder = put(x, y, 'G')
internal fun LevelBuilder.pickBomb(x: Int, y: Int): LevelBuilder = put(x, y, '+')
internal fun LevelBuilder.pickLadder(x: Int, y: Int): LevelBuilder = put(x, y, 'L')
internal fun LevelBuilder.pickBrick(x: Int, y: Int): LevelBuilder = put(x, y, 'k')

/**
 * Shared switch/gate geometry on floor standing row 10 (`pier(2, 21, 10)`):
 * - Gate at `(14, 10)` with steel column x=14 rows 0..9.
 * - Switch `s` at `(6, 5)` on ledge 3..13 (stand row 5, solid row 6), ladder at x=2.
 * - Safe bomb spot for Mario: `(5, 5)` (left of switch, never hit by intact-switch balls).
 *   Blast from `(5, 5)` covers x=3..7 (destroys switch at 6); Mario escapes to ladder `(2, 5)`
 *   and descends to floor row 10 during the fuse.
 * - With `withCannon = true`: `<` cannon at `(11, 5)` fires left; use `period = 300` so switch
 *   hits happen at ~116, ~416, ~716 (300-tick quiet windows between hits).
 */
internal fun LevelBuilder.cannonSwitchGate(withCannon: Boolean = true, gx: Int = 14): LevelBuilder {
    pier(2, 21, 10)
    vline(gx, 0, 9, '=')
    put(gx, 10, 'G')
    ledge(3, gx - 1, 5)
    rungs(2, 5, 10)
    put(6, 5, 's')
    if (withCannon) put(11, 5, '<')
    return this
}

/**
 * Standard boss arena (w=26, h=15, standY=11, floor top row 12):
 * - Boss stands on floor at (20, 10..11); its bolts travel on rows 10 and 11.
 * - Safe ladder at x=15 reaches row 7 (and safe ledge 2..14 at row 7), well above fire rows.
 * - Bomb at (18, 11) reaches boss cell (20, 11) via horizontal blast radius 2; retreat to (15, 8) is quick.
 * - Boss-dropped crates fall at x=1 (into left sea) and x=24 (into right sea), never blocking the bomb lane.
 * - One W on the left ledge gives targetTotal > 0; defeating the boss dispels all W for the win.
 */
internal fun bossArena(
    id: String,
    title: String,
    zh: String,
    theme: Theme,
    bossType: String,
    hp: Int,
    periodTicks: Int,
    w: Int = 26,
    h: Int = 15,
    liquid: Char = '~',
): LevelData {
    val b = lb(id, title, zh, theme, w, h).seaWalls(liquid, h - 3)
    val standY = h - 4 // 11
    b.pier(2, w - 3, standY) // 2..23
    val bx = w - 6 // 20
    val by = standY - 1 // 10 -> feet occupy row 11, resting on floor row 12
    b.ledge(2, 14, standY - 4) // left safe platform, stand row 7, solid row 8
    b.rungs(15, standY - 4, standY) // safe ladder at x=15, rungs rows 7..11
    b.put(3, standY, 'P')
    b.put(5, standY - 4, 'W')
    b.put(4, standY - 4, '+')
    b.put(7, standY - 4, '*')
    b.sign(
        4, standY,
        "把炸弹放在 Boss 左侧地面（距它 2 格）再立刻撤回 x=15 梯子爬上高台！打倒 Boss 会让所有魔法砖消失",
    )
    b.hint("Plant bombs at (18, floor row), retreat up the x=15 ladder to row 8 or above.")
    return b.finish(
        bombs = hp * 4 + 2,
        ladders = 2,
        bricks = 4,
        cannonPeriodTicks = 240,
        boss = BossData(
            type = bossType,
            x = bx,
            y = by,
            periodTicks = periodTicks,
            hp = hp,
            drops = listOf(1 to 1, w - 2 to 1),
        ),
    )
}
