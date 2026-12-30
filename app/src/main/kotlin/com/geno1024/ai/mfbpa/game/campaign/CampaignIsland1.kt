package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

internal fun island1Levels(): List<LevelData> = listOf(
    l1_1(), l1_2(), l1_3(), l1_4(), l1_5(), l1_6(), l1_7(), l1_8(), l1_9(), l1_10(), l1_11(),
    l1_12(), l1_13(), l1_14(), l1_15(), l1_16(), l1_17(), l1_18(), l1_19(), l1_20(), l1_21(), l1_22(),
)

private fun grass(id: String, title: String, zh: String, w: Int = 24, h: Int = 14): LevelBuilder =
    lb(id, title, zh, Theme.GRASS, w, h).seaWalls('~', h - 3)

private fun l1_1() = grass("1-1", "First Push", "第一推").run {
    pier(3, 20, 10)
    ledge(6, 20, 6)
    rungs(5, 6, 10)
    put(7, 10, 'P')
    put(18, 10, 'W')
    put(18, 6, 'W')
    coin(12, 6)
    sign(9, 10, "把带星的魔法木砖推进水里！Mario 不会跳，上高台爬左边的梯子")
    hint("Push both star-marked wood blocks right into the sea. Climb the left ladder for the upper deck.")
    finish(bombs = 2, ladders = 2, bricks = 4)
}

private fun l1_2() = grass("1-2", "Two Bays", "左右海湾").run {
    pier(3, 20, 10)
    ledge(13, 20, 6)
    rungs(12, 6, 10)
    put(11, 10, 'P')
    put(5, 10, 'W')
    put(18, 6, 'W')
    coin(16, 6)
    sign(9, 10, "左边的砖往左推下海，爬梯子到高台把右边的砖也推下海")
    finish(bombs = 2, ladders = 2, bricks = 4)
}

private fun l1_3() = grass("1-3", "Bomb Lesson", "炸弹教学").run {
    pier(3, 20, 10)
    put(4, 10, 'P')
    put(11, 10, 'W')
    put(17, 10, 'W')
    coin(19, 10)
    sign(6, 10, "炸弹键在脚下放炸弹，立刻跑开至少 3 格！爆炸也会伤到 Mario")
    finish(bombs = 4, ladders = 1, bricks = 2)
}

private fun l1_4() = grass("1-4", "Ladder Up", "梯子上台").run {
    pier(3, 20, 10)
    ledge(10, 20, 5)
    rungs(9, 7, 10)
    put(5, 10, 'P')
    put(17, 10, 'W')
    put(17, 5, 'W')
    coin(13, 5)
    sign(6, 9, "梯子不够高？爬到最后爬在梯子上再按梯子键，就能一格一格往上接！")
    finish(bombs = 2, ladders = 6, bricks = 3)
}

private fun l1_5() = grass("1-5", "Branch Sign", "岔路口").run {
    pier(3, 20, 10)
    ledge(8, 20, 6)
    rungs(7, 6, 10)
    put(10, 10, 'P')
    put(4, 10, 'W')
    put(17, 10, 'W')
    put(15, 6, 'W')
    coin(11, 6)
    sign(5, 9, "地图上方的岔路通往支线 A（A-1 到 A-7）！")
    finish(bombs = 2, ladders = 2, bricks = 4)
}

private fun l1_6() = grass("1-6", "Brick Bridge", "铺砖过沟").run {
    pier(3, 9, 10)
    pier(15, 20, 10)
    moat(10, 14, 11, '~')
    put(8, 10, 'P')
    put(5, 10, 'W')
    put(18, 10, 'W')
    pickBrick(16, 10)
    sign(4, 9, "按住 ↓ 再按砖块键，在身前沟沿铺平桥，边铺边往前走！")
    finish(bombs = 2, ladders = 2, bricks = 10)
}

private fun l1_7(): LevelData {
    val b = grass("1-7", "Hidden Stairs", "隐藏台阶", w = 28, h = 14)
    b.pier(2, 24, 10)
    b.rungs(4, 5, 10)
    b.ledge(5, 13, 5)
    b.rect(14, 7, 15, 7, '#')
    b.rect(16, 8, 17, 8, '#')
    b.ledge(18, 20, 8)
    b.ring(19, 8)
    b.put(6, 10, 'P')
    b.put(3, 10, 'W')
    b.put(10, 10, 'W')
    b.coin(12, 5)
    b.sign(7, 9, "左边梯子爬上高台后往右走下台阶，尽头光环通往秘密跳关船 Z-1！")
    b.sign(14, 5, "踩进光环可登上 Z-1；想先通本关就从地面推砖")
    return b.finish(bombs = 4, ladders = 3, bricks = 4, warpTo = "Z-1")
}

private fun l1_8() = grass("1-8", "Two Decks", "上下两层").run {
    pier(3, 20, 10)
    ledge(6, 20, 6)
    rungs(5, 6, 10)
    put(7, 10, 'P')
    put(17, 10, 'W')
    put(17, 6, 'W')
    coin(11, 6)
    sign(8, 10, "上下两层各有一块目标，别漏了头顶")
    finish(bombs = 2, ladders = 2, bricks = 4)
}

private fun l1_9() = grass("1-9", "Push, Don't Bomb", "只能推不能炸").run {
    pier(3, 20, 10)
    ledge(7, 20, 5)
    rungs(6, 5, 10)
    put(11, 10, 'P')
    put(4, 10, 'W')
    put(19, 10, 'W')
    put(18, 5, 'W')
    coin(9, 5)
    sign(11, 9, "这里的魔法砖只能推下海！乱炸的话 Mario 就死翘翘了！")
    hint("noBombTargets is ON: push all three W blocks into the bays; bombing W kills you.")
    finish(bombs = 3, ladders = 2, bricks = 2, noBombTargets = true)
}

private fun l1_10() = grass("1-10", "Mix and Match", "推炸并用").run {
    pier(3, 10, 10)
    pier(14, 20, 10)
    moat(11, 13, 11, '~')
    ledge(15, 20, 5)
    rungs(14, 5, 10)
    put(7, 10, 'P')
    put(5, 10, 'W')
    put(18, 10, 'W')
    put(17, 5, 'W')
    coin(12, 10)
    sign(7, 9, "左边砖往左推下海；用 ↓+砖 铺过水沟，爬梯子去右侧高台")
    finish(bombs = 3, ladders = 3, bricks = 8)
}

private fun l1_11() = grass("1-11", "Three Tiers", "三层推台").run {
    pier(3, 20, 10)
    ledge(2, 7, 8)
    rungs(8, 8, 10)
    ledge(16, 21, 5)
    rungs(15, 5, 10)
    put(11, 10, 'P')
    put(4, 10, 'W')
    put(3, 8, 'W')
    put(20, 5, 'W')
    coin(5, 8)
    sign(10, 9, "三层台各有 1 块目标：左边两块往左推下海，右上那块往右推下海")
    finish(bombs = 4, ladders = 4, bricks = 4)
}

private fun l1_12() = grass("1-12", "Brick Steps", "叠砖台阶").run {
    pier(3, 20, 10)
    ledge(12, 20, 5)
    put(7, 10, 'P')
    put(5, 10, 'W')
    put(17, 5, 'W')
    coin(14, 5)
    sign(4, 9, "不按方向连按砖块键，会在身前叠砖并自动站上去——搭斜梯上台！")
    finish(bombs = 3, ladders = 0, bricks = 10)
}

private fun l1_13() = grass("1-13", "Gate Key", "开关与闸门").run {
    cannonSwitchGate(withCannon = true, gx = 14)
    put(4, 10, 'P')
    put(9, 10, 'W')
    put(19, 10, 'W')
    coin(4, 5)
    sign(5, 10, "高台炮弹会反复打中开关让闸门开合。在闸门关闭的瞬间炸掉开关可把它冻在打开状态！")
    hint("Stand at (5,5) on ladder-side ledge. Right after gatesOpen flips to false, plant bomb at (5,5), climb down x=2.")
    finish(bombs = 4, ladders = 2, bricks = 2, cannonPeriodTicks = 300)
}

private fun l1_14() = grass("1-14", "Hedgehog Path", "刺猬小路").run {
    pier(3, 20, 10)
    ledge(10, 20, 6)
    rungs(9, 6, 10)
    put(7, 10, 'P')
    put(4, 10, 'W')
    put(17, 6, 'W')
    put(16, 10, '^') // even x -> moves right away from spawn; stays on right floor lane
    coin(14, 6)
    sign(6, 9, "刺猬碰到就死！它不会爬梯子——爬上左边梯子绕开它，或用炸弹炸掉它")
    finish(bombs = 5, ladders = 2, bricks = 3)
}

private fun l1_15() = grass("1-15", "Wedge Stack", "顶砖楔形").run {
    pier(3, 20, 10)
    put(12, 10, 'W')
    put(12, 9, 'W')
    put(18, 10, 'W')
    put(6, 10, 'P')
    coin(15, 10)
    sign(6, 9, "推走最下面的砖钻进去，用头顶住上面的砖块，再往左出来放炸弹一起炸！")
    hint("Push bottom W right, duck left out from under the top W, bomb from afar to clear both.")
    finish(bombs = 6, ladders = 2, bricks = 2)
}

private fun l1_16() = grass("1-16", "Two Shores", "两岸推砖").run {
    pier(3, 20, 10)
    ledge(8, 20, 6)
    rungs(7, 6, 10)
    put(10, 10, 'P')
    put(4, 10, 'W')
    put(16, 6, 'W')
    coin(13, 6)
    pickBomb(12, 10)
    sign(9, 10, "左边的砖往左推下海，右边的梯子通向高台")
    finish(bombs = 3, ladders = 3, bricks = 4)
}

private fun l1_17() = grass("1-17", "Crate Yard", "木箱场").run {
    pier(3, 20, 10)
    ledge(8, 20, 5)
    rungs(7, 5, 10)
    ledge(10, 14, 2)
    put(11, 2, 'B')
    put(13, 2, 'B')
    put(12, 10, 'P')
    put(15, 10, 'W')
    put(16, 5, 'W')
    put(4, 10, 'B')
    sign(11, 9, "木箱 B 也能推但不是目标——只有带星标的 W 才算！")
    finish(bombs = 4, ladders = 2, bricks = 4)
}

private fun l1_18() = grass("1-18", "Two Moats", "双水沟", w = 26, h = 14).run {
    pier(2, 6, 10)
    pier(11, 15, 10)
    pier(20, 23, 10)
    moat(7, 10, 11, '~')
    moat(16, 19, 11, '~')
    put(4, 10, 'P')
    put(5, 10, 'W')
    put(13, 10, 'W')
    put(22, 10, 'W')
    coin(14, 10)
    sign(3, 9, "砖推进沟里会直接沉掉！人要过沟就用 ↓+砖 铺桥")
    finish(bombs = 3, ladders = 2, bricks = 12)
}

private fun l1_19() = grass("1-19", "Ice Bricks", "冰砖海岸").run {
    pier(3, 20, 10)
    ledge(7, 20, 5)
    rungs(6, 5, 10)
    ledge(9, 15, 2)
    put(10, 2, 'C')
    put(13, 2, 'C')
    put(10, 10, 'P')
    put(4, 10, 'C')
    put(17, 10, 'W')
    put(16, 5, 'W')
    sign(11, 9, "冰砖一颗炸弹就碎，也能推下海——但冰砖不是目标，不用全清！")
    finish(bombs = 4, ladders = 2, bricks = 4)
}

private fun l1_20() = grass("1-20", "Island Finale", "岛屿终章").run {
    pier(3, 10, 10)
    pier(14, 20, 10)
    moat(11, 13, 11, '~')
    ledge(4, 10, 5)
    rungs(3, 5, 10)
    ledge(15, 20, 5)
    rungs(14, 5, 10)
    put(7, 10, 'P')
    put(8, 5, 'W')
    put(18, 10, 'W')
    put(18, 5, 'W')
    pickBomb(5, 10)
    coin(6, 5)
    sign(5, 9, "跳关船会直接送到这里！左高台砖推进中间水沟，右边两块推下右侧大海")
    finish(bombs = 4, ladders = 4, bricks = 10)
}

private fun l1_21() = grass("1-21", "Kamek's Gate", "法师门前").run {
    pier(3, 20, 10)
    ledge(10, 20, 6)
    rungs(9, 6, 10)
    put(7, 10, 'P')
    put(5, 10, 'W')
    put(11, 10, 'B')
    put(14, 10, '^')
    put(16, 6, 'W')
    coin(13, 6)
    sign(5, 9, "推木箱 B 撞刺猬可以直接压死它！清完前面这批砖就能见到卡梅克")
    finish(bombs = 5, ladders = 3, bricks = 4)
}

private fun l1_22(): LevelData = bossArena(
    "1-22", "Kamek of the Meadow", "草原魔法师卡梅克",
    Theme.GRASS, "KAMEK", hp = 2, periodTicks = 300,
)
