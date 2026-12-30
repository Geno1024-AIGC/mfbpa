package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

internal fun island4Levels(): List<LevelData> = listOf(
    i4(1), i4(2), i4(3), i4(4), i4(5), i4(6), i4_7(), i4(8), i4(9), i4(10), i4(11), i4_12(),
)

private fun keep(
    id: String,
    title: String,
    zh: String,
    theme: Theme = Theme.LAVA,
    w: Int = 24,
    h: Int = 14,
): LevelBuilder = lb(id, title, zh, theme, w, h).seaWalls('!', h - 3)

private fun i4(n: Int): LevelData = when (n) {
    1 -> keep("4-1", "Lava Shore", "熔岩之岸").run {
        pier(3, 20, 10)
        ledge(6, 20, 6)
        rungs(5, 6, 10)
        put(8, 10, 'P')
        put(17, 10, 'W')
        put(16, 6, 'W')
        coin(12, 6)
        sign(8, 9, "欢迎来到酷霸王领地！岩浆和水一样能吞掉魔法砖，但 Mario 掉进去也会立刻烧死")
        finish(bombs = 4, ladders = 2, bricks = 4)
    }
    2 -> keep("4-2", "Lava Bridge", "熔岩架桥").run {
        pier(3, 9, 10)
        pier(14, 20, 10)
        moat(10, 13, 11, '!')
        put(6, 10, 'P')
        put(4, 10, 'W')
        put(18, 10, 'W')
        pickBrick(15, 10)
        coin(11, 9)
        sign(5, 9, "岩浆沟不能蹚！按住 ↓+砖 在沟沿铺平桥，边铺边走；砖块本身不会下沉")
        finish(bombs = 4, ladders = 2, bricks = 10)
    }
    3 -> keep("4-3", "Ash Terraces", "灰烬阶地", theme = Theme.CASTLE).run {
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
        sign(10, 9, "城寨两层火力台：左台砖往左推下熔岩，右台砖往右推下熔岩")
        finish(bombs = 4, ladders = 3, bricks = 4)
    }
    4 -> keep("4-4", "Cinder Switch", "熔渣开关", theme = Theme.CASTLE).run {
        cannonSwitchGate(withCannon = true, gx = 14)
        put(4, 10, 'P')
        put(9, 10, 'W')
        put(19, 10, 'W')
        coin(4, 5)
        sign(5, 10, "城堡闸门由炮火开关驱动。抓准关闭时机炸毁开关，让它永远保持开启")
        finish(bombs = 5, ladders = 2, bricks = 3, cannonPeriodTicks = 300)
    }
    5 -> keep("4-5", "Magma Moats", "岩浆双沟", w = 26, h = 14).run {
        pier(2, 6, 10)
        pier(11, 15, 10)
        pier(20, 23, 10)
        moat(7, 10, 11, '!')
        moat(16, 19, 11, '!')
        put(4, 10, 'P')
        put(5, 10, 'W')
        put(13, 10, 'W')
        put(22, 10, 'W')
        sign(3, 9, "双岩浆沟：砖推进沟会沉入岩浆，人过桥必须铺砖；中间砖也可推入右侧沟")
        finish(bombs = 5, ladders = 2, bricks = 14)
    }
    6 -> keep("4-6", "Obsidian Vault", "黑曜铁库", theme = Theme.CASTLE).run {
        pier(3, 20, 10)
        ledge(6, 20, 6)
        rungs(5, 6, 10)
        iron(12, 10)
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(17, 6, 'W')
        put(10, 10, 'B')
        coin(14, 6)
        sign(8, 9, "铁块 I 挡在路中央：别在它身上浪费炸弹，左砖往左推、高台砖往右推即可")
        finish(bombs = 5, ladders = 3, bricks = 4)
    }
    8 -> keep("4-8", "Lava Steps", "熔岩叠梯").run {
        pier(3, 20, 10)
        ledge(12, 20, 4)
        put(8, 10, 'P')
        put(3, 10, 'W')
        put(17, 4, 'W')
        coin(14, 4)
        sign(7, 9, "没有现成梯子就到 x=5 朝右叠 6 块砖当台阶，一步登到高台左沿")
        finish(bombs = 4, ladders = 2, bricks = 12)
    }
    9 -> keep("4-9", "Iron & Ember", "只推不炸熔岩版", theme = Theme.CASTLE).run {
        pier(3, 20, 10)
        ledge(7, 20, 5)
        rungs(6, 5, 10)
        put(11, 10, 'P')
        put(4, 10, 'W')
        put(19, 10, 'W')
        put(17, 5, 'W')
        coin(10, 5)
        sign(11, 9, "魔王下令禁止炸毁魔法砖！把三块 W 全推进岩浆海")
        finish(bombs = 5, ladders = 2, bricks = 3, noBombTargets = true)
    }
    10 -> keep("4-10", "Hedgehog Forge", "刺猬锻造间").run {
        pier(2, 21, 10)
        ledge(8, 13, 6)
        put(9, 6, '^')
        put(12, 6, '^')
        put(8, 10, 'P')
        put(4, 10, 'W')
        put(19, 10, 'W')
        coin(10, 6)
        sign(7, 9, "头顶锻造台上的刺猬下不来！在地面安心把左右两块砖推进两侧岩浆")
        finish(bombs = 5, ladders = 2, bricks = 4)
    }
    11 -> keep("4-11", "Bowser's Antechamber", "酷霸王前厅", theme = Theme.CASTLE).run {
        pier(3, 20, 10)
        ledge(7, 20, 5)
        rungs(6, 5, 10)
        ledge(10, 15, 2)
        put(11, 2, 'C')
        put(13, 2, 'C')
        put(9, 10, 'P')
        put(4, 10, 'W')
        put(16, 5, 'W')
        pickBomb(12, 10)
        pickLadder(14, 10)
        coin(12, 5)
        sign(8, 9, "前面就是库巴大魔王的王座厅！拿上补给，备好至少 15 颗炸弹再战")
        finish(bombs = 10, ladders = 3, bricks = 6)
    }
    else -> throw IllegalArgumentException("unexpected island4 normal $n")
}

private fun i4_7(): LevelData = keep("4-7", "Cannon Barrage", "躲炮弹剩砖", theme = Theme.CASTLE).run {
    pier(2, 21, 10)
    // Steel bunker roof above floor corridor (solid steel row 8 -> Mario on row 10 is sheltered).
    ledge(4, 19, 7, '=')
    // Heavy crossfire above the bunker on rows 6 and 7: bonus coins up top are risky,
    // floor lane row 10 stays completely safe without spending bricks.
    cannonR(2, 6)
    cannonL(21, 7)
    put(8, 10, 'P')
    put(5, 10, 'W')
    put(12, 10, 'W')
    put(18, 10, 'W')
    coin(8, 7)
    coin(12, 7)
    coin(16, 7)
    pickBrick(15, 10)
    sign(8, 9, "重炮封死了上层走廊！在钢板屋顶下走地面用推/炸清砖，一颗铺盾砖都不用花——躲炮弹剩砖！")
    hint("Stay on floor row 10 under the steel roof (row 8). Cannons fire on rows 6 and 7 only. Push W(5,10) left to lava x=1 and W(18,10) right to lava x=22; bomb W(12,10) from (11,10) and retreat left.")
    finish(bombs = 8, ladders = 2, bricks = 24, cannonPeriodTicks = 180)
}

private fun i4_12(): LevelData = bossArena(
    "4-12", "Bowser, Block Tyrant", "酷霸王·砖块暴君",
    Theme.CASTLE, "BOWSER", hp = 5, periodTicks = 260, liquid = '!',
)
