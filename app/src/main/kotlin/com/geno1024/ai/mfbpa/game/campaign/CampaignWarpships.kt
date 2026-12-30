package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

private const val WARPSHIP_RULE_ZH =
    "跳关船规则：乘飞船抵达出口光环后，沿途跳过的关卡全部变绿可直接通行，但目的地关卡仍需亲自通关一次！"

internal fun warpshipLevels(): List<LevelData> = listOf(z1(), z2(), z3())

private fun shipShell(id: String, title: String, zh: String, w: Int, h: Int): LevelBuilder =
    lb(id, title, zh, Theme.SHIP, w, h).apply {
        vline(0, 0, h - 1, '=')
        vline(w - 1, 0, h - 1, '=')
        hline(0, w - 1, 0, '=')
        hline(0, w - 1, h - 1, '=')
    }

private fun z1(): LevelData = shipShell("Z-1", "Warpship Z-1", "跳关飞船 Z-1", 28, 14).run {
    pier(1, 26, 11, '#') // bottom hull deck stand row 11
    ledge(5, 22, 7) // mid deck stand row 7, solid row 8
    rungs(4, 7, 11) // ladder hull -> mid deck
    ledge(10, 25, 3) // top deck stand row 3, solid row 4
    rungs(9, 3, 7) // ladder mid deck -> top deck (bottom rung (9,7) on mid deck)
    ring(23, 3)
    put(2, 11, 'P')
    cannonR(1, 5) // fires along row 5 (between decks, never on a standing route)
    cannonL(26, 9) // fires along row 9 (under mid deck, above hull floor)
    coin(7, 11)
    coin(12, 7)
    coin(16, 3)
    vline(25, 10, 11, '=') // stern boiler column away from ladder x=4
    sign(5, 10, WARPSHIP_RULE_ZH)
    sign(11, 6, "本船终点：1-20「岛屿终章」！沿梯子爬到顶层甲板右端光环即可降落")
    hint("Route to ring: walk to x=4 on hull (row 11), climb to row 7, walk right to ladder x=9, climb to row 3, walk right to ring (23,3).")
    finish(
        bombs = 0,
        ladders = 0,
        bricks = 0,
        cannonPeriodTicks = 150,
        timeLimitSec = 55,
        warpTo = "1-20",
        warpUnlocks = "1-20",
    )
}

private fun z2(): LevelData = shipShell("Z-2", "Warpship Z-2", "跳关飞船 Z-2", 28, 14).run {
    pier(1, 26, 11, '#') // hull stand row 11
    ledge(6, 24, 8) // deck A stand row 8, solid row 9
    rungs(5, 8, 11) // left ladder hull -> deck A
    ledge(4, 21, 4) // deck B stand row 4, solid row 5
    rungs(22, 4, 8) // right ladder deck A -> deck B (bottom (22,8) on deck A)
    ring(6, 4)
    put(3, 11, 'P')
    cannonR(1, 6) // row 6 between decks A and B, off route
    cannonL(26, 10) // row 10 under deck A, off route
    coin(10, 11)
    coin(14, 8)
    coin(14, 4)
    sign(4, 10, WARPSHIP_RULE_ZH)
    sign(7, 7, "本船终点：3-1！三层折返甲板：左梯上二层，横穿到右梯上三层，再走到左端光环")
    hint("Route: climb x=5 to row 8, cross right to x=22, climb to row 4, walk left to ring (6,4).")
    finish(
        bombs = 0,
        ladders = 0,
        bricks = 0,
        cannonPeriodTicks = 160,
        timeLimitSec = 60,
        warpTo = "3-1",
        warpUnlocks = "3-1",
    )
}

private fun z3(): LevelData = shipShell("Z-3", "Warpship Z-3", "跳关飞船 Z-3", 30, 15).run {
    pier(1, 28, 12, '#') // hull stand row 12, solid rows 13..14
    ledge(3, 12, 8) // port observation deck stand row 8
    rungs(2, 8, 12) // port side ladder
    rungs(15, 4, 12) // central engine chimney ladder rows 4..12 (column 15 clear of side decks)
    ledge(16, 27, 4) // starboard bridge stand row 4, solid row 5
    ledge(18, 25, 9) // lower starboard engine platform (below route, decorative)
    ring(26, 4)
    put(3, 12, 'P')
    put(23, 7, '=') // steel stop so stern cannonballs stay in stern nook x=24..27 row 7
    cannonL(28, 7) // fires left along row 7 into steel stop at x=23; chimney x=15 unreachable
    coin(15, 10)
    coin(15, 7)
    coin(20, 4)
    coin(7, 8)
    sign(4, 11, WARPSHIP_RULE_ZH)
    sign(16, 11, "本船终点：3-15「云端堡门」！沿中央主烟囱长梯直上舰桥，右走到光环")
    hint("Route: walk right along hull row 12 to x=15, climb chimney ladder up to row 4, step right onto bridge and walk to ring (26,4).")
    finish(
        bombs = 0,
        ladders = 0,
        bricks = 0,
        cannonPeriodTicks = 200,
        timeLimitSec = 65,
        warpTo = "3-15",
        warpUnlocks = "3-15",
    )
}
