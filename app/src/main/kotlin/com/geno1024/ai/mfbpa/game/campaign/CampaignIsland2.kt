package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

internal fun island2Levels(): List<LevelData> = listOf(
    i2(1), i2(2), i2_3(), i2(4), i2(5), i2(6), i2(7), i2(8), i2(9), i2(10),
    i2(11), i2(12), i2(13), i2_14(), i2(15), i2(16), i2(17), i2(18), i2(19), i2(20),
    i2(21), i2(22), i2_23(), i2_24(), i2_25(),
)

private fun ice(id: String, title: String, zh: String, w: Int = 24, h: Int = 14): LevelBuilder =
    lb(id, title, zh, Theme.ICE, w, h).seaWalls('~', h - 3)

private fun i2(n: Int): LevelData = when (n) {
    1 -> ice("2-1", "Frost Shore", "寒冰海岸").run {
        pier(3, 20, 10)
        ledge(6, 20, 6)
        rungs(5, 6, 10)
        ledge(8, 12, 3)
        put(9, 3, 'C')
        put(11, 3, 'C')
        put(7, 10, 'P')
        put(18, 10, 'W')
        put(17, 6, 'W')
        coin(14, 6)
        sign(8, 10, "欢迎来到寒冰洞窟！高处冰砖 C 不是目标，清星标木砖即可")
        finish(bombs = 4, ladders = 2, bricks = 4)
    }
    2 -> ice("2-2", "Ice Shelf", "浮冰架").run {
        pier(3, 10, 10)
        pier(14, 20, 10)
        moat(11, 13, 11, '~')
        ledge(15, 20, 5)
        rungs(14, 5, 10)
        put(6, 10, 'P')
        put(5, 10, 'W')
        put(8, 10, 'C')
        put(17, 10, 'W')
        put(18, 5, 'W')
        sign(4, 9, "冰砖可以推进水沟沉掉；铺砖过了沟去右边高台")
        finish(bombs = 4, ladders = 3, bricks = 8)
    }
    4 -> ice("2-4", "Blue Ladders", "蓝冰三层台").run {
        pier(3, 20, 10)
        ledge(5, 20, 7)
        ledge(5, 20, 4)
        rungs(4, 4, 10)
        put(7, 10, 'P')
        put(18, 10, 'W')
        put(17, 7, 'W')
        put(16, 4, 'W')
        coin(9, 4)
        sign(7, 9, "三层冰台共用左边一根长梯，三层砖都可以从右沿推下海湾")
        finish(bombs = 4, ladders = 2, bricks = 3)
    }
    5 -> ice("2-5", "Snowball Hedge", "雪原刺猬").run {
        pier(3, 20, 10)
        ledge(8, 20, 6)
        rungs(7, 6, 10)
        put(5, 10, 'P')
        put(4, 10, 'W')
        put(11, 10, 'B')
        put(13, 10, '^')
        put(16, 6, 'W')
        sign(5, 9, "推木箱 B 向右撞刺猬能把它压死，再把木箱推进海！")
        finish(bombs = 5, ladders = 2, bricks = 3)
    }
    6 -> ice("2-6", "Branch B Gate", "支线 B 入口").run {
        pier(3, 20, 10)
        ledge(7, 20, 6)
        rungs(6, 6, 10)
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(17, 10, 'W')
        put(16, 6, 'W')
        coin(10, 6)
        sign(9, 10, "地图上方通往支线 B（B-1 到 B-7）")
        finish(bombs = 4, ladders = 3, bricks = 4)
    }
    7 -> ice("2-7", "Ice Decor", "冰砖装饰台").run {
        pier(3, 20, 10)
        ledge(11, 20, 5)
        rungs(10, 5, 10)
        ledge(13, 16, 2)
        put(14, 2, 'C')
        put(5, 10, 'C')
        put(8, 10, 'P')
        put(18, 10, 'W')
        put(17, 5, 'W')
        coin(12, 5)
        sign(8, 9, "C 冰砖一炸就碎也能推下海，但不是过关目标")
        finish(bombs = 5, ladders = 2, bricks = 4)
    }
    8 -> ice("2-8", "Icicle Drop", "冰柱落水").run {
        pier(3, 10, 10)
        pier(13, 20, 10)
        moat(11, 12, 11, '~')
        ledge(4, 11, 4)
        rungs(3, 4, 10)
        ledge(14, 20, 6)
        rungs(13, 6, 10)
        put(6, 4, 'P')
        put(7, 10, 'W')
        put(8, 4, 'W')
        put(17, 10, 'W')
        put(17, 6, 'W')
        coin(5, 4)
        sign(6, 3, "高台左砖往右推落进中间水沟！地面砖也可推进沟，铺砖过沟清右边")
        finish(bombs = 4, ladders = 4, bricks = 8)
    }
    9 -> ice("2-9", "Cold Moat", "寒冷双沟", w = 26, h = 14).run {
        pier(2, 6, 10)
        pier(11, 15, 10)
        pier(20, 23, 10)
        moat(7, 10, 11, '~')
        moat(16, 19, 11, '~')
        put(4, 10, 'P')
        put(5, 10, 'W')
        put(13, 10, 'W')
        put(22, 10, 'W')
        sign(3, 9, "三块冰岸两道沟：砖可推进沟里沉掉，人走 ↓+砖 桥")
        finish(bombs = 5, ladders = 2, bricks = 14)
    }
    10 -> ice("2-10", "Crystal Switch", "水晶开关").run {
        cannonSwitchGate(withCannon = true, gx = 14)
        put(4, 10, 'P')
        put(9, 10, 'W')
        put(19, 10, 'W')
        coin(4, 5)
        sign(5, 10, "闸门关闭的瞬间炸掉开关，就能把闸门永久冻在开状态！")
        finish(bombs = 5, ladders = 2, bricks = 3, cannonPeriodTicks = 300)
    }
    11 -> ice("2-11", "Glacier Terraces", "冰川三砖").run {
        pier(3, 20, 10)
        ledge(3, 7, 6)
        rungs(8, 6, 10)
        ledge(16, 20, 6)
        rungs(15, 6, 10)
        put(11, 10, 'P')
        put(5, 6, 'W')
        put(18, 6, 'W')
        put(17, 10, 'W')
        coin(4, 6)
        sign(10, 9, "左台砖推下左沿落海；右台和地面右砖往右推下海")
        finish(bombs = 4, ladders = 3, bricks = 4)
    }
    12 -> ice("2-12", "Twin Ledges", "对称双台").run {
        pier(3, 20, 10)
        ledge(2, 9, 6)
        ledge(14, 21, 6)
        rungs(10, 6, 10)
        rungs(13, 6, 10)
        put(11, 10, 'P')
        put(5, 6, 'W')
        put(17, 6, 'W')
        put(19, 10, 'W')
        coin(8, 6)
        sign(10, 9, "左右外沿伸到海湾上方，把砖往外侧推直接掉海里")
        finish(bombs = 5, ladders = 3, bricks = 4)
    }
    13 -> ice("2-13", "Cavern Approach", "洞窟深处").run {
        pier(3, 20, 10)
        ledge(6, 20, 6)
        rungs(5, 6, 10)
        ledge(8, 11, 3)
        put(10, 3, 'C')
        put(7, 10, 'P')
        put(17, 10, 'W')
        put(16, 6, 'W')
        pickBomb(12, 10)
        sign(6, 9, "前方冷气刺骨——路上有炸弹补给，清完这批砖就接近冰洞主宰了")
        finish(bombs = 5, ladders = 2, bricks = 4)
    }
    15 -> ice("2-15", "Hail Shower", "冰雹冰台").run {
        pier(3, 20, 10)
        ledge(4, 20, 6)
        rungs(3, 6, 10)
        ledge(6, 12, 3)
        put(7, 3, 'C')
        put(10, 3, 'C')
        put(7, 10, 'P')
        put(18, 10, 'W')
        put(14, 6, 'W')
        coin(18, 6)
        sign(7, 9, "目标只有 W，高处冰砖不用管")
        finish(bombs = 5, ladders = 2, bricks = 4)
    }
    16 -> ice("2-16", "Narrow Ledges", "薄冰窄岛", w = 26, h = 14).run {
        pier(2, 5, 10)
        pier(11, 14, 10)
        pier(20, 23, 10)
        moat(6, 10, 11, '~')
        moat(15, 19, 11, '~')
        put(4, 10, 'P')
        put(3, 10, 'W')
        put(12, 10, 'W')
        put(22, 10, 'W')
        coin(13, 10)
        sign(3, 9, "左砖往左推下海；中砖右推进沟；右砖推下右海湾")
        finish(bombs = 5, ladders = 3, bricks = 14)
    }
    17 -> ice("2-17", "Switchback", "折返梯").run {
        pier(3, 20, 10)
        ledge(2, 11, 7)
        ledge(13, 21, 4)
        rungs(12, 4, 10)
        put(8, 10, 'P')
        put(5, 7, 'W')
        put(17, 4, 'W')
        put(17, 10, 'W')
        coin(9, 7)
        sign(6, 9, "中间长梯直通两个不同高度的平台：左台砖往左推、右台砖往右推")
        finish(bombs = 5, ladders = 3, bricks = 4)
    }
    18 -> ice("2-18", "Powder Keg", "冰窖爆破").run {
        pier(3, 20, 10)
        ledge(8, 20, 6)
        rungs(7, 6, 10)
        ledge(10, 14, 3)
        put(12, 3, 'C')
        put(4, 10, 'C')
        put(5, 10, 'P')
        put(18, 10, 'W')
        put(12, 6, 'W')
        coin(18, 6)
        sign(6, 9, "梯子左侧冰砖不用管；走上高台绕到 W 左边往右推下海")
        finish(bombs = 6, ladders = 2, bricks = 3)
    }
    19 -> ice("2-19", "Return Junction", "回归岔口").run {
        pier(3, 20, 10)
        ledge(7, 20, 6)
        rungs(6, 6, 10)
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(17, 10, 'W')
        put(16, 6, 'W')
        coin(12, 6)
        sign(8, 9, "支线 B 的归途在这里汇合")
        finish(bombs = 4, ladders = 3, bricks = 4)
    }
    20 -> ice("2-20", "Frozen Foundry", "寒冰工坊").run {
        cannonSwitchGate(withCannon = false, gx = 14)
        put(4, 10, 'P')
        put(9, 10, 'W')
        put(19, 10, 'W')
        coin(4, 5)
        sign(5, 10, "这里没有炮弹打开关——炸一下开关就会把闸门打开并永久固定！")
        finish(bombs = 5, ladders = 3, bricks = 4)
    }
    21 -> ice("2-21", "Crevasse", "冰缝深渊", w = 26, h = 14).run {
        pier(2, 6, 10)
        pier(11, 15, 10)
        pier(20, 23, 10)
        moat(7, 10, 11, '~')
        moat(16, 19, 11, '~')
        put(4, 10, 'P')
        put(5, 10, 'W')
        put(14, 10, 'W')
        put(22, 10, 'W')
        pickLadder(12, 10)
        pickBomb(20, 10)
        sign(3, 9, "冰缝又宽又深，备足砖块搭桥；路上有梯子和炸弹补给")
        finish(bombs = 4, ladders = 4, bricks = 14)
    }
    22 -> ice("2-22", "Kamek's Antechamber", "法师前厅").run {
        pier(3, 20, 10)
        ledge(7, 20, 5)
        rungs(6, 5, 10)
        ledge(10, 13, 2)
        put(11, 2, 'C')
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(11, 10, 'B')
        put(13, 10, '^')
        put(15, 5, 'W')
        pickBomb(18, 5)
        sign(7, 9, "卡梅克的冰卫就在下一关！推木箱压死刺猬再上高台清砖")
        finish(bombs = 6, ladders = 3, bricks = 4)
    }
    else -> throw IllegalArgumentException("unexpected island2 normal $n")
}

private fun i2_3() = ice("2-3", "Brick Stack Ring", "叠砖登船").run {
    pier(3, 20, 10)
    put(8, 10, 'P')
    put(4, 10, 'W')
    put(20, 10, 'W')
    ring(17, 5)
    coin(14, 4)
    sign(8, 9, "叠砖块，走到圈圈上！（不按方向连按砖块键往上叠）")
    hint("Walk to tile x=12 on floor facing right, then press Brick 5 times to step onto ring at (17,5).")
    finish(bombs = 4, ladders = 2, bricks = 14, warpTo = "Z-2")
}

private fun i2_14() = ice("2-14", "Do Not Bomb Magic", "不要炸掉魔法砖块").run {
    pier(3, 20, 10)
    ledge(7, 20, 5)
    rungs(6, 5, 10)
    put(11, 10, 'P')
    put(4, 10, 'W')
    put(19, 10, 'W')
    put(17, 5, 'W')
    coin(10, 5)
    sign(11, 9, "不要炸掉魔法砖块！只能用推的把它们送下海")
    hint("noBombTargets is ON: push every W into water, never bomb a W.")
    finish(bombs = 5, ladders = 3, bricks = 3, noBombTargets = true)
}

private fun i2_23() = ice("2-23", "Hedgehog & Switch", "刺猬与开关").run {
    cannonSwitchGate(withCannon = true, gx = 14)
    // Raised hedgehog pen below switch ledge on the left, with steel bumper on right.
    ledge(9, 12, 8) // solid row 9, stand row 8
    put(13, 8, '=') // bumper stops crate and hog
    rungs(8, 8, 10) // ladder left of pen from floor row 10 to row 8
    put(9, 8, 'B')
    put(11, 8, '^')
    put(4, 10, 'P')
    put(10, 10, 'W') // floor left of gate: push right through open gate after W2 cleared
    put(19, 10, 'W') // right of gate
    coin(4, 5)
    sign(4, 9, "上方梯子去炸高台开关；下方梯子推木箱压死刺猬。清两处 W 过关！")
    hint("1) Climb x=8 ladder, push crate right to squash hedgehog against bumper, climb back down. " +
        "2) Freeze switch at (6,5) open right after gatesOpen becomes false. 3) Push W2 then W1 right into bay 22.")
    finish(bombs = 6, ladders = 3, bricks = 6, cannonPeriodTicks = 300)
}

private fun i2_24() = ice("2-24", "Crossfire Switches", "炮火开关阵").run {
    cannonSwitchGate(withCannon = true, gx = 14)
    rungs(13, 5, 10) // shortcut ladder through right end of switch ledge
    put(21, 8, '<') // right crossfire cannon along row 8 (blocked by steel column x=14, above floor row 10)
    put(4, 10, 'P')
    put(9, 10, 'W')
    put(19, 10, 'W')
    coin(12, 5)
    sign(4, 10, "左侧炮击开关让闸门开合不定；右侧第 8 排也有交叉炮火，地面行走最安全")
    finish(bombs = 5, ladders = 3, bricks = 4, cannonPeriodTicks = 300)
}

private fun i2_25(): LevelData = bossArena(
    "2-25", "Kamek of the Frost", "寒冰魔法师卡梅克",
    Theme.ICE, "KAMEK", hp = 3, periodTicks = 300,
)
