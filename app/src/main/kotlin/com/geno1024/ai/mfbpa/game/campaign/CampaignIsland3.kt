package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

internal fun island3Levels(): List<LevelData> = listOf(
    i3(1), i3(2), i3(3), i3_4(), i3(5), i3(6), i3(7), i3(8), i3(9), i3(10),
    i3(11), i3(12), i3(13), i3(14), i3(15), i3(16), i3(17), i3_18(),
)

private fun sky(id: String, title: String, zh: String, w: Int = 24, h: Int = 14): LevelBuilder =
    lb(id, title, zh, Theme.SKY, w, h).seaWalls('~', h - 3)

private fun i3(n: Int): LevelData = when (n) {
    1 -> sky("3-1", "Cloud Pier", "云端栈桥").run {
        pier(3, 20, 10)
        ledge(7, 20, 6)
        rungs(6, 6, 10)
        put(9, 10, 'P')
        put(4, 10, 'W')
        put(17, 6, 'W')
        coin(13, 6)
        sign(9, 9, "欢迎来到云端群岛！左砖推下左海湾，爬梯子到云台上把砖往右推下云海")
        finish(bombs = 4, ladders = 3, bricks = 4)
    }
    2 -> sky("3-2", "Sky Bridges", "浮云吊桥").run {
        pier(3, 8, 10)
        pier(13, 20, 10)
        moat(9, 12, 11, '~')
        put(6, 10, 'P')
        put(4, 10, 'W')
        put(18, 10, 'W')
        pickBrick(14, 10)
        sign(5, 9, "按住 ↓ 加砖块键架桥跨过 4 格云沟；收集砖块补给别浪费")
        finish(bombs = 4, ladders = 2, bricks = 10)
    }
    3 -> sky("3-3", "Gale Terraces", "高空三重台").run {
        pier(3, 20, 10)
        ledge(3, 9, 7)
        rungs(10, 7, 10)
        ledge(14, 20, 4)
        rungs(13, 4, 10)
        put(11, 10, 'P')
        put(4, 7, 'W')
        put(18, 4, 'W')
        coin(6, 7)
        coin(17, 4)
        sign(10, 9, "左台砖往左推出台沿落海；右台砖往右推出台沿落海（梯子在台内侧不会挡推路）")
        finish(bombs = 4, ladders = 3, bricks = 4)
    }
    5 -> sky("3-5", "Iron Obstinate", "你炸不掉一个铁块").run {
        pier(3, 20, 10)
        iron(11, 10)
        iron(11, 9)
        ledge(8, 14, 6)
        rungs(7, 6, 10)
        rungs(15, 6, 10)
        put(8, 10, 'P')
        put(5, 10, 'W')
        put(18, 10, 'W')
        coin(11, 6)
        sign(8, 9, "你炸不掉一个铁块！铁块挡推也挡爆炸。从它两侧梯子爬上人行天桥绕过去！")
        hint("Iron I blocks pushes and absorbs bomb blasts. Push W1 left into left bay; take ladder x=7 over the overpass to ladder x=15 for W2.")
        finish(bombs = 5, ladders = 2, bricks = 4)
    }
    6 -> sky("3-6", "Branch C Signpost", "支线 C 岔路").run {
        pier(3, 20, 10)
        ledge(8, 20, 6)
        rungs(7, 6, 10)
        put(10, 10, 'P')
        put(4, 10, 'W')
        put(17, 6, 'W')
        coin(12, 6)
        sign(5, 9, "地图下方通往支线 C「筑城砖」（C-1～C-7）：砖块极多但梯子稀缺，考验精准铺砖！")
        finish(bombs = 4, ladders = 3, bricks = 6)
    }
    7 -> sky("3-7", "Sky Moats", "云海双沟", w = 26, h = 14).run {
        pier(2, 6, 10)
        pier(11, 15, 10)
        pier(20, 23, 10)
        moat(7, 10, 11, '~')
        moat(16, 19, 11, '~')
        put(4, 10, 'P')
        put(5, 10, 'W')
        put(13, 10, 'W')
        put(22, 10, 'W')
        sign(3, 9, "砖可以直接推进云沟沉掉；人要过沟用 ↓+砖 平铺桥面")
        finish(bombs = 4, ladders = 2, bricks = 14)
    }
    8 -> sky("3-8", "Ladder Chain", "接梯登天").run {
        pier(3, 20, 10)
        ledge(10, 20, 6)
        rungs(9, 9, 10)
        put(5, 10, 'P')
        put(4, 10, 'W')
        put(17, 6, 'W')
        coin(14, 6)
        sign(5, 9, "旧梯子断在第 9 排！爬到顶再按 Up 悬空挂住，连按梯子键接两格就能上台")
        hint("Climb x=9 to row 9, press Up once to hang at row 8, Ladder, Up to row 7, Ladder, Up to row 6, step right.")
        finish(bombs = 4, ladders = 8, bricks = 4)
    }
    9 -> sky("3-9", "Push Only Sky", "云端只推不炸").run {
        pier(3, 20, 10)
        ledge(7, 20, 5)
        rungs(6, 5, 10)
        put(11, 10, 'P')
        put(4, 10, 'W')
        put(19, 10, 'W')
        put(17, 5, 'W')
        coin(10, 5)
        sign(11, 9, "高空风大点不着引线？本关魔法砖禁炸，老老实实推下海！")
        finish(bombs = 4, ladders = 2, bricks = 3, noBombTargets = true)
    }
    10 -> sky("3-10", "Switch in the Sky", "云端闸门").run {
        cannonSwitchGate(withCannon = true, gx = 14)
        put(4, 10, 'P')
        put(9, 10, 'W')
        put(19, 10, 'W')
        coin(4, 5)
        sign(5, 10, "炮弹打中开关会让闸门一开一合。趁闸门刚关上时炸掉开关，就能冻在常开！")
        finish(bombs = 5, ladders = 2, bricks = 3, cannonPeriodTicks = 300)
    }
    11 -> sky("3-11", "Crate & Hedgehog", "云端刺猬箱").run {
        pier(3, 20, 10)
        ledge(10, 20, 6)
        rungs(9, 6, 10)
        put(7, 10, 'P')
        put(4, 10, 'W')
        put(12, 10, 'B')
        put(15, 10, '^')
        put(16, 6, 'W')
        coin(13, 6)
        sign(6, 9, "地面右侧有刺猬巡逻！不必硬闯——左砖推下海，爬梯子走云台解决上面的砖")
        finish(bombs = 5, ladders = 2, bricks = 4)
    }
    12 -> sky("3-12", "Sky Steps", "叠砖上云端").run {
        pier(3, 20, 10)
        ledge(12, 20, 4)
        put(8, 10, 'P')
        put(3, 10, 'W')
        put(17, 4, 'W')
        coin(14, 4)
        sign(7, 9, "在 x=5 处朝右连按 6 次砖块键，搭斜梯直达高台左沿！")
        finish(bombs = 4, ladders = 2, bricks = 10)
    }
    13 -> sky("3-13", "Crosswind Cannons", "横风炮廊").run {
        pier(3, 20, 10)
        ledge(6, 20, 6)
        rungs(5, 6, 10)
        ledge(3, 21, 2)
        cannonL(20, 2)
        cannonR(4, 2)
        put(9, 10, 'P')
        put(12, 6, 'W')
        put(17, 6, 'W')
        coin(15, 6)
        sign(8, 9, "头顶第 2 排有对流横风炮火，云台上的你在第 6 排完全打不到——安心推砖！")
        finish(bombs = 5, ladders = 2, bricks = 4, cannonPeriodTicks = 200)
    }
    14 -> sky("3-14", "Twin Sky Bridges", "双飞桥", w = 28, h = 14).run {
        pier(2, 7, 10)
        pier(13, 16, 10)
        pier(22, 25, 10)
        moat(8, 12, 11, '~')
        moat(17, 21, 11, '~')
        ledge(23, 25, 5)
        rungs(22, 5, 10)
        put(4, 10, 'P')
        put(5, 10, 'W')
        put(14, 10, 'W')
        put(24, 5, 'W')
        coin(12, 10)
        sign(3, 9, "两道宽云沟都要 ↓+砖 架桥，最后爬右侧高台推最后一块砖")
        finish(bombs = 5, ladders = 3, bricks = 20)
    }
    15 -> sky("3-15", "Sky Citadel Gate", "云端堡门").run {
        pier(3, 20, 10)
        ledge(7, 12, 6)
        rungs(6, 6, 10)
        ledge(15, 20, 3)
        rungs(14, 3, 10)
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(17, 3, 'W')
        put(19, 3, 'W')
        coin(10, 6)
        coin(16, 3)
        sign(8, 9, "从跳关船 Z-3 直达这里！沿途跳过的关卡已变绿可通行，但本关仍需亲自通关一次")
        finish(bombs = 5, ladders = 4, bricks = 5)
    }
    16 -> sky("3-16", "Branch C Return", "支线 C 归途").run {
        pier(3, 20, 10)
        ledge(8, 20, 5)
        rungs(7, 5, 10)
        put(10, 10, 'P')
        put(4, 10, 'W')
        put(18, 10, 'W')
        put(16, 5, 'W')
        coin(11, 5)
        sign(9, 9, "支线 C「筑城砖」在地图下方与这里汇合，技巧娴熟后可顺路全清")
        finish(bombs = 4, ladders = 3, bricks = 5)
    }
    17 -> sky("3-17", "Before the Storm", "风暴前夕").run {
        pier(3, 20, 10)
        ledge(7, 20, 6)
        rungs(6, 6, 10)
        ledge(10, 15, 3)
        put(11, 3, 'C')
        put(14, 3, 'C')
        put(9, 10, 'P')
        put(4, 10, 'W')
        put(17, 6, 'W')
        pickBomb(13, 10)
        coin(13, 6)
        sign(8, 9, "卡梅克在云岛顶端兴风作浪！清完这道防线就上去决战")
        finish(bombs = 6, ladders = 3, bricks = 4)
    }
    else -> throw IllegalArgumentException("unexpected island3 normal $n")
}

private fun i3_4(): LevelData {
    val b = sky("3-4", "Cloud Warp Secret", "云端秘道", w = 28, h = 14)
    b.pier(3, 21, 10) // floor stand row 10 at x=3..21; left bay x=1..2, right sea x=22..26
    b.ledge(8, 18, 5) // stand row 5, solid row 6 at x=8..18
    b.rungs(7, 5, 10) // ladder left of upper ledge
    b.rect(22, 3, 23, 12, '#') // tall rock pillar rising from the sea: top stand row 2 at x=22..23
    b.rungs(21, 2, 10) // long ladder from floor (21,10) straight up to (21,2) beside pillar top
    b.rect(24, 8, 26, 8, '#') // hidden drop nook ledge (stand row 7 at x=24..26, right steel wall x=27)
    b.ring(25, 7)
    b.put(9, 10, 'P')
    b.put(4, 10, 'W') // left floor W -> push left from x=5 into left bay x=1..2
    b.put(16, 5, 'W') // upper ledge W -> push right off x=18 edge down column 19 into sea
    b.coin(14, 5)
    b.coin(24, 6)
    b.sign(9, 9, "秘道：右端高塔长梯一路爬到顶（第 2 排），翻过塔顶向右跳下，落进隐藏光环小台！")
    b.sign(21, 4, "从塔顶 (22,2) 向右走到 (24,2) 落下即可踩环登 Z-3；不清本关也能回头继续")
    b.hint("Warp route: walk to (21,10), climb ladder x=21 up to (21,2), walk right to (24,2), fall to nook row 7, walk right to ring (25,7).")
    b.hint("Normal clear: push floor W at (4,10) left into bay; climb ladder x=7 to upper ledge and push W (16,5) right off edge x=18 into sea.")
    return b.finish(bombs = 4, ladders = 10, bricks = 6, warpTo = "Z-3")
}

private fun i3_18(): LevelData = bossArena(
    "3-18", "Kamek of the Tempest", "风暴魔法师卡梅克",
    Theme.SKY, "KAMEK", hp = 3, periodTicks = 260,
)
