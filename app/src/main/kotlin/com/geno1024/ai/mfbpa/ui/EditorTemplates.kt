package com.geno1024.ai.mfbpa.ui

import com.geno1024.ai.mfbpa.game.BossData
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.SignData
import com.geno1024.ai.mfbpa.game.Theme

/** Pure grid-editing operations for the level editor (no Android/Compose imports). */
object EditorTemplates {

    fun blankDraft(width: Int = 24, height: Int = 14): LevelData {
        val w = width.coerceIn(8, 40)
        val h = height.coerceIn(6, 20)
        val rows = MutableList(h) { y ->
            buildString {
                for (x in 0 until w) {
                    append(if (y >= h - 2) '#' else '.')
                }
            }
        }.toMutableList()
        fun set(x: Int, y: Int, ch: Char) {
            val line = rows[y].toCharArray()
            line[x] = ch
            rows[y] = String(line)
        }
        val py = h - 3
        set(3, py, 'P')
        set(8, py, 'W')
        set(10, py, 'W')
        set(14, py, 'H')
        // Elevated ledge with target blocks above ladder
        for (x in 12..18) set(x, py - 4, '#')
        set(13, py - 5, 'W')
        set(16, py - 5, 'W')
        set(5, py - 1, '*')
        set(6, py - 1, '*')
        set(7, py - 1, '*')
        // Side walls so targets cannot be pushed off the edge
        for (y in 0 until h) {
            set(0, y, '=')
            set(w - 1, y, '=')
        }
        return LevelData(
            id = "my_level",
            title = "My Custom Level",
            titleZh = "我的自制关卡",
            theme = Theme.GRASS,
            rows = rows,
            bombs = 6,
            ladders = 6,
            bricks = 6,
            hints = listOf("推动或炸毁所有橙色魔法木砖 W 即可过关！"),
        )
    }

    fun paintCell(level: LevelData, x: Int, y: Int, ch: Char): LevelData {
        if (x !in 0 until level.gridWidth || y !in 0 until level.gridHeight) return level
        if (ch !in LevelData.LEGEND_CHARS) return level
        val w = level.gridWidth
        val mutable = level.normalizedRows().map { it.toCharArray() }.toMutableList()
        if (ch == 'P') {
            // Guarantee single spawn point.
            for (yy in 0 until level.gridHeight) {
                for (xx in 0 until w) {
                    if (mutable[yy][xx] == 'P' && !(xx == x && yy == y)) mutable[yy][xx] = '.'
                }
            }
        }
        mutable[y][x] = ch
        // Placing solid/boss-hostile things on a cell removes nothing from signs metadata;
        // caller can clean signs if desired, but signposts float as overlays.
        return level.copy(rows = mutable.map { String(it) })
    }

    fun resizeGrid(level: LevelData, newW: Int, newH: Int): LevelData {
        val w = newW.coerceIn(8, 40)
        val h = newH.coerceIn(6, 20)
        val old = level.normalizedRows()
        val rows = MutableList(h) { y ->
            if (y >= old.size) {
                // New bottom rows inherit solid ground so the level stays enclosed.
                buildString { repeat(w) { append('#') } }
            } else {
                buildString {
                    for (x in 0 until w) append(if (x < old[y].length) old[y][x] else '.')
                }
            }
        }
        val boss = level.boss?.let { b ->
            val nx = b.x.coerceIn(0, w - 2)
            val ny = b.y.coerceIn(0, h - 2)
            if (nx != b.x || ny != b.y) b.copy(x = nx, y = ny) else b
        }
        val signs = level.signs.filter { it.x in 0 until w && it.y in 0 until h }
        return level.copy(rows = rows, boss = boss, signs = signs)
    }

    fun setBossAt(level: LevelData, x: Int, y: Int, type: String? = null): LevelData {
        val b = level.boss
        val t = type ?: b?.type ?: "KAMEK"
        val nx = x.coerceIn(0, level.gridWidth - 2)
        val ny = y.coerceIn(0, level.gridHeight - 2)
        val period = b?.periodTicks ?: 360
        val hp = b?.hp ?: 3
        val drops = (b?.drops ?: emptyList()).filter { (dx, dy) -> dx in 0 until level.gridWidth && dy in 0 until level.gridHeight }
        return level.copy(boss = BossData(t, nx, ny, period, hp, drops))
    }

    fun upsertSign(level: LevelData, x: Int, y: Int, textZh: String): LevelData {
        val trimmed = textZh.trim()
        if (trimmed.isEmpty()) return removeSign(level, x, y)
        val others = level.signs.filterNot { it.x == x && it.y == y }
        val updated = others + SignData(x, y, text = trimmed, textZh = trimmed)
        return level.copy(signs = updated.sortedWith(compareBy({ it.y }, { it.x })))
    }

    fun removeSign(level: LevelData, x: Int, y: Int): LevelData =
        level.copy(signs = level.signs.filterNot { it.x == x && it.y == y })
}
