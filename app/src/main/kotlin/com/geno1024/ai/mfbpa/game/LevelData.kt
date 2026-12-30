package com.geno1024.ai.mfbpa.game

import org.json.JSONArray
import org.json.JSONObject

data class SignData(
    val x: Int,
    val y: Int,
    val text: String,
    val textZh: String = text,
)

data class BossData(
    val type: String, // "KAMEK" or "BOWSER"
    val x: Int,
    val y: Int, // top-left body cell (boss occupies columns x..x+1 and rows y..y+1)
    val periodTicks: Int = 360,
    val hp: Int = 3,
    val drops: List<Pair<Int, Int>> = emptyList(), // cells above arena from which blocks drop
)

/**
 * JSON-serializable level definition using a readable character grid plus metadata.
 * Pure Kotlin + org.json (works on Android and on JVM unit tests).
 */
data class LevelData(
    val id: String,
    val title: String,
    val titleZh: String = title,
    val theme: Theme = Theme.GRASS,
    val rows: List<String>,
    val bombs: Int = 0,
    val ladders: Int = 0,
    val bricks: Int = 0,
    val requiredCoins: Int = 0,
    val noBombTargets: Boolean = false,
    val gatesOpen: Boolean = false,
    val cannonPeriodTicks: Int = 160,
    val timeLimitSec: Int = 0,
    val warpTo: String? = null,
    val warpUnlocks: String? = null,
    val boss: BossData? = null,
    val signs: List<SignData> = emptyList(),
    val hints: List<String> = emptyList(),
) {
    val rawWidth: Int get() = rows.maxOfOrNull { it.length } ?: 0
    val gridWidth: Int get() = rawWidth.coerceIn(8, 40)
    val gridHeight: Int get() = rows.size.coerceIn(6, 20)
    val width: Int get() = gridWidth
    val height: Int get() = gridHeight

    fun normalizedRows(): List<String> {
        val w = gridWidth
        return List(gridHeight) { y ->
            val line = rows.getOrElse(y) { "" }
            when {
                line.length == w -> line
                line.length < w -> line.padEnd(w, '.')
                else -> line.substring(0, w)
            }
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("formatVersion", 1)
        put("id", id)
        put("title", title)
        put("titleZh", titleZh)
        put("theme", theme.name)
        put("bombs", bombs)
        put("ladders", ladders)
        put("bricks", bricks)
        put("requiredCoins", requiredCoins)
        put("noBombTargets", noBombTargets)
        put("gatesOpen", gatesOpen)
        put("cannonPeriodTicks", cannonPeriodTicks)
        put("timeLimitSec", timeLimitSec)
        if (warpTo != null) put("warpTo", warpTo)
        if (warpUnlocks != null) put("warpUnlocks", warpUnlocks)
        boss?.let { b ->
            put(
                "boss",
                JSONObject()
                    .put("type", b.type)
                    .put("x", b.x)
                    .put("y", b.y)
                    .put("periodTicks", b.periodTicks)
                    .put("hp", b.hp)
                    .put("drops", JSONArray().apply {
                        b.drops.forEach { (x, y) -> put(JSONArray().put(x).put(y)) }
                    }),
            )
        }
        put("signs", JSONArray().apply {
            signs.forEach { s ->
                put(JSONObject().put("x", s.x).put("y", s.y).put("text", s.text).put("textZh", s.textZh))
            }
        })
        put("hints", JSONArray().apply { hints.forEach { put(it) } })
        put("grid", JSONArray().apply { normalizedRows().forEach { put(it) } })
    }

    fun toJsonString(): String = toJson().toString(2)

    /** Structural validation returning a list of human-readable problems (empty = valid). */
    fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (!id.matches(Regex("[A-Za-z0-9_-]{1,24}"))) errors += "关卡 ID 只能含字母/数字/-/_（1~24 位）"
        if (rawWidth < 8 || rawWidth > 40) errors += "宽度需在 8~40 之间（当前 $rawWidth）"
        if (rows.size < 6 || rows.size > 20) errors += "高度需在 6~20 行之间（当前 ${rows.size}）"
        val norm = normalizedRows()
        val w = gridWidth
        val h = gridHeight
        var spawns = 0
        var wood = 0
        var coins = 0
        for (y in 0 until h) {
            val line = norm[y]
            for (x in 0 until w) {
                val ch = line[x]
                if (ch !in LEGEND_CHARS) errors += "未知字符 '$ch' 位于 ($x,$y)"
                if (ch == 'P') spawns++
                if (ch == 'W') wood++
                if (ch == '*') coins++
            }
        }
        if (spawns != 1) errors += "必须有且仅有 1 个出生点 P（当前 $spawns 个）"
        if (requiredCoins > coins) errors += "目标金币数 requiredCoins=$requiredCoins 超过关卡金币总数 $coins"
        val ringExit = !warpTo.isNullOrBlank()
        if (wood == 0 && boss == null && !ringExit) {
            errors += "至少需要 1 个魔法木砖 W、Boss 或跳关出口环 O"
        }
        if (ringExit && wood == 0 && (warpUnlocks != null) && timeLimitSec <= 0) {
            errors += "限时跳关关（warpUnlocks 非空）必须设置 timeLimitSec 限时"
        }
        if (warpUnlocks != null && timeLimitSec <= 0) {
            errors += "跳关关（warpUnlocks 非空）必须设置 timeLimitSec 限时"
        }
        boss?.let { b ->
            if (b.type != "KAMEK" && b.type != "BOWSER") errors += "Boss 类型须为 KAMEK 或 BOWSER"
            if (b.x !in 0 until w - 1 || b.y !in 0 until h - 1) errors += "Boss 坐标越界（需留出 2×2 身体空间）"
            if (b.hp < 1) errors += "Boss HP 需 >= 1"
        }
        return errors.distinct()
    }

    companion object {
        const val LEGEND_CHARS = ".#=~!HsG<>OWBIC*+Lk^P"

        fun fromJson(text: String): LevelData = fromJson(JSONObject(text))

        fun fromJson(root: JSONObject): LevelData {
            val gridArr = root.optJSONArray("grid") ?: JSONArray()
            val rows = mutableListOf<String>()
            for (i in 0 until gridArr.length()) rows += gridArr.optString(i, "")
            if (rows.isEmpty()) throw IllegalArgumentException("关卡 JSON 缺少非空 grid 数组")

            val theme = runCatching { Theme.valueOf(root.optString("theme", "GRASS").uppercase()) }
                .getOrDefault(Theme.GRASS)

            val bossObj = root.optJSONObject("boss")
            val boss = bossObj?.let { b ->
                val dropsArr = b.optJSONArray("drops")
                val drops = mutableListOf<Pair<Int, Int>>()
                if (dropsArr != null) {
                    for (i in 0 until dropsArr.length()) {
                        val p = dropsArr.optJSONArray(i)
                        if (p != null && p.length() >= 2) drops += Pair(p.optInt(0), p.optInt(1))
                    }
                }
                BossData(
                    type = b.optString("type", "KAMEK").uppercase(),
                    x = b.optInt("x", 0),
                    y = b.optInt("y", 0),
                    periodTicks = b.optInt("periodTicks", 360).coerceIn(60, 3600),
                    hp = b.optInt("hp", 3).coerceIn(1, 99),
                    drops = drops,
                )
            }

            val signsArr = root.optJSONArray("signs")
            val signs = mutableListOf<SignData>()
            if (signsArr != null) {
                for (i in 0 until signsArr.length()) {
                    val s = signsArr.optJSONObject(i) ?: continue
                    val text = s.optString("text", "")
                    signs += SignData(
                        x = s.optInt("x", 0),
                        y = s.optInt("y", 0),
                        text = text,
                        textZh = s.optString("textZh", text),
                    )
                }
            }

            val hintsArr = root.optJSONArray("hints")
            val hints = mutableListOf<String>()
            if (hintsArr != null) {
                for (i in 0 until hintsArr.length()) hints += hintsArr.optString(i)
            }

            return LevelData(
                id = root.optString("id", "custom").trim().ifBlank { "custom" },
                title = root.optString("title", "Custom Level"),
                titleZh = root.optString("titleZh", root.optString("title", "自定义关卡")),
                theme = theme,
                rows = rows,
                bombs = root.optInt("bombs", 0).coerceIn(0, 99),
                ladders = root.optInt("ladders", 0).coerceIn(0, 99),
                bricks = root.optInt("bricks", 0).coerceIn(0, 99),
                requiredCoins = root.optInt("requiredCoins", 0).coerceIn(0, 999),
                noBombTargets = root.optBoolean("noBombTargets", false),
                gatesOpen = root.optBoolean("gatesOpen", false),
                cannonPeriodTicks = root.optInt("cannonPeriodTicks", 160).coerceIn(40, 3600),
                timeLimitSec = root.optInt("timeLimitSec", 0).coerceIn(0, 3600),
                warpTo = root.optString("warpTo", "").trim().takeIf { it.isNotEmpty() },
                warpUnlocks = root.optString("warpUnlocks", "").trim().takeIf { it.isNotEmpty() },
                boss = boss,
                signs = signs,
                hints = hints,
            )
        }

        /** Builds a LevelData from an ASCII block (trimmed of leading/trailing blank lines). */
        fun fromAscii(
            id: String,
            title: String,
            titleZh: String,
            ascii: String,
            theme: Theme = Theme.GRASS,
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
            signs: List<SignData> = emptyList(),
            hints: List<String> = emptyList(),
        ): LevelData {
            val lines = ascii.trim('\n').lines().map { it.trimEnd('\r') }
            val maxW = lines.maxOf { it.length }
            val padded = lines.map { it.padEnd(maxW, '.') }
            return LevelData(
                id = id,
                title = title,
                titleZh = titleZh,
                theme = theme,
                rows = padded,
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
                signs = signs,
                hints = hints,
            )
        }
    }
}
