package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

internal fun branchALevels(): List<LevelData> = listOf(
    lb("A-1", "Branch A: Meadow Gate", "支线 A1 草原门", Theme.GRASS).seaWalls().run {
        pier(3, 20, 10)
        ledge(6, 20, 6)
        rungs(5, 6, 10)
        put(8, 10, 'P')
        put(17, 10, 'W')
        put(16, 6, 'W')
        coin(11, 6)
        sign(8, 9, "支线 A 共 7 关，从 1-5 岔出并在 1-14 汇合")
        finish(bombs = 4, ladders = 2, bricks = 4)
    },
    lb("A-2", "Branch A: Brook Gap", "支线 A2 溪谷", Theme.GRASS).seaWalls().run {
        pier(3, 9, 10)
        pier(14, 20, 10)
        moat(10, 13, 11, '~')
        put(6, 10, 'P')
        put(4, 10, 'W')
        put(18, 10, 'W')
        coin(11, 9)
        finish(bombs = 4, ladders = 2, bricks = 10)
    },
    lb("A-3", "Branch A: Sky Stack", "支线 A3 叠砖云梯", Theme.SKY).seaWalls().run {
        pier(3, 20, 10)
        ledge(12, 20, 4)
        put(8, 10, 'P')
        put(3, 10, 'W')
        put(17, 4, 'W')
        coin(14, 4)
        finish(bombs = 4, ladders = 2, bricks = 10)
    },
    lb("A-4", "Branch A: Gentle Hands", "支线 A4 手下留情", Theme.SKY).seaWalls().run {
        pier(3, 20, 10)
        ledge(7, 20, 5)
        rungs(6, 5, 10)
        put(11, 10, 'P')
        put(4, 10, 'W')
        put(19, 10, 'W')
        put(17, 5, 'W')
        sign(11, 9, "禁止轰炸魔法砖，全部推进大海")
        finish(bombs = 3, ladders = 2, bricks = 3, noBombTargets = true)
    },
    lb("A-5", "Branch A: Crate Sidecar", "支线 A5 木箱陪衬", Theme.GRASS).seaWalls().run {
        pier(3, 20, 10)
        ledge(8, 20, 5)
        rungs(7, 5, 10)
        put(10, 10, 'P')
        put(4, 10, 'W')
        put(16, 5, 'W')
        put(12, 10, 'B')
        put(14, 10, 'C')
        coin(11, 5)
        sign(9, 9, "木箱 B 与冰砖 C 都不是目标——别为它们耽误时间")
        finish(bombs = 4, ladders = 2, bricks = 4)
    },
    lb("A-6", "Branch A: Quiet Switch", "支线 A6 无声开关", Theme.GRASS).seaWalls().run {
        cannonSwitchGate(withCannon = false, gx = 14)
        put(4, 10, 'P')
        put(9, 10, 'W')
        put(19, 10, 'W')
        coin(4, 5)
        sign(5, 10, "没有炮弹碰这个开关：炸它一下，开关报废但闸门永久打开！")
        finish(bombs = 4, ladders = 2, bricks = 3)
    },
    lb("A-7", "Branch A: Homeward", "支线 A7 归途", Theme.SKY).seaWalls().run {
        pier(3, 20, 10)
        ledge(10, 20, 6)
        rungs(9, 6, 10)
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(16, 6, 'W')
        pickBomb(12, 10)
        pickBrick(14, 10)
        coin(13, 6)
        finish(bombs = 4, ladders = 3, bricks = 4)
    },
)

internal fun branchBLevels(): List<LevelData> = listOf(
    lb("B-1", "Branch B: Frost Entry", "支线 B1 寒冰入口", Theme.ICE).seaWalls().run {
        pier(3, 20, 10)
        ledge(7, 20, 6)
        rungs(6, 6, 10)
        put(9, 10, 'P')
        put(4, 10, 'W')
        put(17, 6, 'W')
        put(10, 10, 'C')
        coin(12, 6)
        finish(bombs = 5, ladders = 2, bricks = 4)
    },
    lb("B-2", "Branch B: Ice Cut", "支线 B2 冰缝", Theme.ICE).seaWalls().run {
        pier(3, 10, 10)
        pier(14, 20, 10)
        moat(11, 13, 11, '~')
        ledge(15, 20, 5)
        rungs(14, 5, 10)
        put(6, 10, 'P')
        put(5, 10, 'W')
        put(17, 10, 'W')
        put(18, 5, 'W')
        coin(12, 10)
        finish(bombs = 5, ladders = 3, bricks = 10)
    },
    lb("B-3", "Branch B: Extension", "支线 B3 接梯练习", Theme.SKY).seaWalls().run {
        pier(3, 20, 10)
        ledge(10, 20, 5)
        rungs(9, 8, 10)
        put(5, 10, 'P')
        put(4, 10, 'W')
        put(17, 5, 'W')
        coin(13, 5)
        sign(5, 9, "梯子差两格到顶：悬空挂住时按梯子键就能把梯子往上接")
        finish(bombs = 8, ladders = 8, bricks = 4)
    },
    lb("B-4", "Branch B: Ice Gate", "支线 B4 寒冰闸门", Theme.ICE).seaWalls().run {
        cannonSwitchGate(withCannon = true, gx = 14)
        put(4, 10, 'P')
        put(9, 10, 'W')
        put(19, 10, 'W')
        coin(4, 5)
        finish(bombs = 5, ladders = 2, bricks = 3, cannonPeriodTicks = 300)
    },
    lb("B-5", "Branch B: Hog Loft", "支线 B5 刺猬阁楼", Theme.ICE).seaWalls().run {
        pier(2, 21, 10)
        ledge(8, 13, 6)
        put(9, 6, '^')
        put(12, 6, '^')
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(19, 10, 'W')
        coin(10, 6)
        sign(7, 9, "刺猬被困在高处阁楼，地面推砖完全不受干扰")
        finish(bombs = 5, ladders = 2, bricks = 4)
    },
    lb("B-6", "Branch B: No Bang", "支线 B6 冷手推砖", Theme.SKY).seaWalls().run {
        pier(3, 20, 10)
        ledge(7, 20, 5)
        rungs(6, 5, 10)
        put(11, 10, 'P')
        put(4, 10, 'W')
        put(19, 10, 'W')
        put(17, 5, 'W')
        sign(11, 9, "冰面禁爆，只能把砖推进冰海")
        finish(bombs = 4, ladders = 2, bricks = 3, noBombTargets = true)
    },
    lb("B-7", "Branch B: Twin Fissures", "支线 B7 双冰隙", Theme.ICE, w = 26, h = 14).seaWalls('~', 11).run {
        pier(2, 6, 10)
        pier(11, 15, 10)
        pier(20, 23, 10)
        moat(7, 10, 11, '~')
        moat(16, 19, 11, '~')
        put(4, 10, 'P')
        put(5, 10, 'W')
        put(13, 10, 'W')
        put(22, 10, 'W')
        finish(bombs = 5, ladders = 2, bricks = 14)
    },
)

private fun cBranch(
    n: Int,
    title: String,
    zh: String,
    w: Int = 24,
    h: Int = 14,
    theme: Theme = Theme.LAVA,
): LevelBuilder = lb("C-$n", title, zh, theme, w, h).seaWalls('!', h - 3)

internal fun branchCLevels(): List<LevelData> = listOf(
    c1(), c2(), c3(), c4(), c5(), c6(), c7(),
)

private fun c1() = cBranch(1, "Brickworks Intake", "筑城砖 C1 入口").run {
    pier(2, 6, 10)
    pier(11, 15, 10)
    pier(20, 23, 10)
    moat(7, 10, 11, '!')
    moat(16, 19, 11, '!')
    put(4, 10, 'P')
    put(5, 10, 'W')
    put(13, 10, 'W')
    put(22, 10, 'W')
    coin(12, 10)
    sign(3, 9, "欢迎来到筑城砖 C 支线：砖管够（30 块）但梯子只有 4 把，多用 ↓+砖 平桥")
    finish(bombs = 6, ladders = 4, bricks = 30)
}

/** C-2: ladders=0, bricks=40. Three lava moats of widths 4 + 6 + 8 = 18 cells:
 *  bridging all three with flush ↓+brick bridges uses exactly 18 bricks -> 22 left. */
private fun c2(): LevelData = cBranch(2, "Eighteen Bricks", "筑城砖 C2 十八砖桥", w = 32, h = 14).run {
    pier(2, 3, 10)
    moat(4, 7, 11, '!')
    pier(8, 9, 10)
    moat(10, 15, 11, '!')
    pier(16, 17, 10)
    moat(18, 25, 11, '!')
    pier(26, 29, 10)
    ledge(24, 29, 6)
    rungs(26, 6, 10) // pre-built ladder (free) onto final ledge
    put(3, 10, 'P')
    put(28, 6, 'W')
    put(28, 10, 'W')
    coin(12, 9)
    sign(3, 9, "本关 0 梯子、40 砖：三道熔岩沟宽 4、6、8，用 ↓+砖 恰好铺 18 块平桥即可过关")
    hint("Bridge widths 4+6+8 = 18 bricks (40 -> 22 left). Climb free ladder x=26 for W(28,6), push both W right into lava x=30.")
    finish(bombs = 2, ladders = 0, bricks = 40)
}

private fun c3() = cBranch(3, "Mason's Courtyard", "筑城砖 C3 石匠院", theme = Theme.CASTLE).run {
    pier(3, 20, 10)
    ledge(6, 20, 6)
    rungs(5, 6, 10)
    put(9, 10, 'P')
    put(4, 10, 'W')
    put(12, 6, 'W')
    put(17, 6, 'W')
    coin(15, 6)
    sign(8, 9, "高台两块砖都从右沿推下岩浆：先推右边那块，再推左边那块")
    finish(bombs = 6, ladders = 4, bricks = 40)
}

/** C-4: ladders=1, bricks=40. Partial rungs x=11 rows 6..10; one placed rung at (11,5)
 *  reaches stand row 4 of ledge 12..20. Script uses exactly 1 ladder (<= 1). */
private fun c4(): LevelData = cBranch(4, "One Ladder Budget", "筑城砖 C4 一梯预算").run {
    pier(3, 20, 10)
    ledge(12, 20, 4)
    rungs(11, 6, 10)
    put(8, 10, 'P')
    put(4, 10, 'W')
    put(17, 4, 'W')
    coin(14, 4)
    sign(7, 9, "梯子预算只有 1 把！预置梯爬到第 6 排，向上挂一格放最后 1 把梯子就能翻上高台")
    hint("Walk to x=11, climb to row 6, Up once to row 5 (hanging), place 1 ladder, Up to row 4, step right onto ledge.")
    finish(bombs = 4, ladders = 1, bricks = 40)
}

/** C-5: ladders=2, bricks=40. Two overhanging ledges each needing 1 placed rung on their side shaft. */
private fun c5(): LevelData = cBranch(5, "Two Ladders Twofold", "筑城砖 C5 双梯分工", theme = Theme.CASTLE, w = 24)
    .run {
        pier(4, 19, 10) // left lava bay x=1..3, right lava bay x=20..22
        ledge(3, 8, 5) // left ledge stand row 5; x=2 left of ledge open down to lava
        rungs(9, 7, 10) // shaft x=9 top rung row 7 -> 1 placed rung reaches row 5
        ledge(14, 20, 4) // right ledge stand row 4; x=21 right of ledge open down to right lava bay
        rungs(13, 6, 10) // shaft x=13 top rung row 6 -> 1 placed rung reaches row 4
        put(11, 10, 'P')
        put(5, 5, 'W')
        put(17, 4, 'W')
        coin(11, 6)
        sign(10, 9, "两把梯子各管一座高台：右侧竖井 x=13 爬到第 6 排接 1 格上第 4 排；左侧竖井 x=9 爬到第 7 排接 1 格上第 5 排")
        finish(bombs = 4, ladders = 2, bricks = 40)
    }

/** C-6: ladders=10, bricks=40. Two overhanging lava-bay ledges via partial shafts plus a floor W into left bay. */
private fun c6(): LevelData = lb("C-6", "Scaffold Skyline", "筑城砖 C6 脚手架天际线", Theme.LAVA, 26, 14)
    .seaWalls('!', 11).run {
        pier(4, 21, 10) // left bay x=1..3, right bay x=22..24
        ledge(2, 6, 6) // stand row 6, solid row 7; x=1 open down to left bay
        rungs(7, 9, 10) // shaft x=7 top rung row 9 -> 2 placed rungs reach row 6
        ledge(19, 23, 5) // stand row 5, solid row 6; x=24 open down to right bay
        rungs(18, 7, 10) // shaft x=18 top rung row 7 -> 1 placed rung reaches row 5
        put(9, 10, 'P')
        put(5, 10, 'W') // floor W left of shaft x=7 -> push left from x=6 into left bay
        put(4, 6, 'W') // left ledge W -> push left off x=2 edge into x=1 lava
        put(21, 5, 'W') // right ledge W -> push right off x=23 edge into x=24 lava
        coin(12, 10)
        sign(8, 9, "10 把梯子随便用：在竖井断档处悬空放梯往上接，左右高台砖都往外侧熔岩里推")
        finish(bombs = 6, ladders = 10, bricks = 40)
    }

/** C-7: ladders=16, bricks=6. Two tall towers climbed mostly by placed ladders. */
private fun c7(): LevelData = lb("C-7", "Tower of Many Rungs", "筑城砖 C7 百梯高塔", Theme.CASTLE, 26, 14)
    .seaWalls('!', 11).run {
        pier(4, 21, 10) // left bay x=1..3, right bay x=22..24
        ledge(2, 5, 3) // tall left cap stand row 3; x=1 open down to left lava bay
        rungs(6, 8, 10) // stub ladder x=6 rows 8..10 -> needs 4 placed rungs to row 3
        ledge(20, 23, 2) // tall right cap stand row 2; x=24 open down to right lava bay
        rungs(19, 8, 10) // stub ladder x=19 rows 8..10 -> needs 5 placed rungs to row 2
        put(11, 10, 'P')
        put(3, 3, 'W')
        put(22, 2, 'W')
        coin(11, 5)
        sign(9, 9, "砖只有 6 块别浪费在高处！你有 16 把梯子——贴着高塔竖井一路接梯登顶")
        finish(bombs = 4, ladders = 16, bricks = 6)
    }
