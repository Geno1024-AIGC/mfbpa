package com.geno1024.ai.mfbpa.ui

import com.geno1024.ai.mfbpa.game.DeathReason
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme

/** Pure-Kotlin UI strings and palette metadata (no Android imports, JVM-testable). */
data class LegendEntry(
    val char: Char,
    val shortLabel: String,
    val description: String,
    val colorRgb: Int, // 0xRRGGBB
)

object UiText {

    val legendEntries: List<LegendEntry> = listOf(
        LegendEntry('.', "空气", "空气 / 橡皮擦：清空该格", 0x16283E),
        LegendEntry('#', "草地", "实心地面（主题外观随关卡主题变化），不可推动或炸毁", 0x8C5A2B),
        LegendEntry('=', "钢铁", "钢块地形：不可炸毁；炮弹也会被挡住", 0xB0BCCB),
        LegendEntry('~', "水", "水：玩家掉入溺水；方块落入水中直接沉没", 0x2C80DE),
        LegendEntry('!', "岩浆", "岩浆：玩家掉入烫死；方块落入沉没", 0xEC5C16),
        LegendEntry('H', "梯子", "固定梯子地形：可攀爬；炸弹爆炸会炸断梯子", 0xD89A50),
        LegendEntry('s', "开关", "开关：被炮弹击中切换铁门开闭；被炸弹炸坏后永久固定为切换后的状态", 0x3CD75C),
        LegendEntry('G', "铁门", "铁门：随开关状态打开或关闭；关闭时挡住玩家与方块", 0x96A4B8),
        LegendEntry('<', "左炮", "左向加农炮：按周期向左发射炮弹（会触发开关、击杀玩家）", 0x4A5260),
        LegendEntry('>', "右炮", "右向加农炮：按周期向右发射炮弹", 0x4A5260),
        LegendEntry('O', "光环", "传送光环：设置 warpTo 后，踩上光环进入目标关卡（触发跳关）", 0xFFE05A),
        LegendEntry('W', "目标", "魔法木砖（关卡目标）：可推动、会下落、怕水怕炸。全部消除且金币达标即过关", 0xE48428),
        LegendEntry('B', "木箱", "普通木箱（非目标）：可推动、可炸毁、会下落；不能靠它过关", 0x9C6634),
        LegendEntry('I', "铁块", "铁块：不可推动、炸不坏，但会受重力下落并沉入水中（可作垫脚石/压重物）", 0x5C6676),
        LegendEntry('C', "冰块", "冰块：可推动、一颗炸弹即可炸碎；非目标方块", 0xA8EAFF),
        LegendEntry('*', "金币", "金币：集齐 requiredCoins（若大于 0）是过关条件之一", 0xFFCC2A),
        LegendEntry('+', "炸弹包", "炸弹补给：拾取后炸弹数量 +1", 0x3A3E4C),
        LegendEntry('L', "梯子包", "梯子补给：拾取后梯子数量 +1", 0x78EB6E),
        LegendEntry('k', "砖块包", "砖块补给：拾取后砖块数量 +1", 0xFF825A),
        LegendEntry('^', "刺猬", "刺猬怪：在地面来回巡逻，碰到即死；可用炸弹炸死", 0xB03478),
        LegendEntry('P', "出生点", "马里奥出生点：每关有且仅有一个（编辑器放置新 P 会自动替换旧 P）", 0xE02A24),
    )

    init {
        require(legendEntries.map { it.char }.joinToString("") == LevelData.LEGEND_CHARS) {
            "Legend entries must cover LEGEND_CHARS exactly in order"
        }
    }

    fun legendFor(ch: Char): LegendEntry = legendEntries.firstOrNull { it.char == ch } ?: legendEntries[0]

    fun deathReasonZh(reason: DeathReason): String = when (reason) {
        DeathReason.NONE -> "挑战失败"
        DeathReason.CRUSHED -> "被高处落下的方块砸扁了（落差 ≥2 格会致命）"
        DeathReason.DROWNED -> "掉进水里溺水了"
        DeathReason.LAVA -> "掉进了滚烫的岩浆"
        DeathReason.EXPLOSION -> "被自己的炸弹炸到了（注意站位，及时撤离）"
        DeathReason.CANNONBALL -> "被加农炮弹击中了"
        DeathReason.FIREBALL -> "被酷霸王的火焰击中了"
        DeathReason.MAGIC_BOLT -> "被卡美克的魔法弹击中了"
        DeathReason.HEDGEHOG -> "碰到了带刺的刺猬怪"
        DeathReason.BOSS -> "被 Boss 击败了"
        DeathReason.TIME_UP -> "时间耗尽！飞船已经飞走了"
        DeathReason.BOMBED_FORBIDDEN_BLOCK -> "本关禁止炸毁魔法木砖 W！爆炸波及了 W 导致失败"
    }

    fun themeLabel(theme: Theme): String = theme.labelZh

    fun bossLabel(type: String): String = when (type) {
        "BOWSER" -> "酷霸王"
        else -> "卡美克"
    }

    /**
     * Summarizes a set of level IDs into compact consecutive ranges per prefix.
     * Example: ["1-8","1-9","1-10","1-11"] -> "1-8 ~ 1-11（共 4 关）".
     */
    fun summarizeNodeIds(ids: Collection<String>): String {
        if (ids.isEmpty()) return "无"
        val byPrefix = LinkedHashMap<String, MutableSet<Int>>()
        val nonStandard = mutableListOf<String>()
        for (id in ids.toSortedSet()) {
            val idx = id.lastIndexOf('-')
            val num = id.substring(idx + 1).toIntOrNull()
            if (idx <= 0 || num == null) {
                nonStandard += id
            } else {
                byPrefix.getOrPut(id.substring(0, idx)) { sortedSetOf() }.add(num)
            }
        }
        val parts = mutableListOf<String>()
        for ((prefix, nums) in byPrefix) {
            val sorted = nums.sorted()
            var start = sorted.first()
            var prev = start
            for (n in sorted.drop(1) + listOf(Int.MIN_VALUE)) {
                if (n == prev + 1) {
                    prev = n
                    continue
                }
                parts += if (start == prev) "$prefix-$start" else "$prefix-$start ~ $prefix-$prev"
                if (n != Int.MIN_VALUE) {
                    start = n
                    prev = n
                }
            }
        }
        parts += nonStandard
        return parts.joinToString("、") + "（共 ${ids.size} 关）"
    }

    fun formatDurationTicks(ticks: Int): String {
        val tenths = (ticks.coerceAtLeast(0) * 10 / 60)
        return "${tenths / 10}.${tenths % 10} 秒"
    }
}
