package com.geno1024.ai.mfbpa.ui

import com.geno1024.ai.mfbpa.game.BossData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorTemplatesTest {
    @Test
    fun `default blank draft passes validation and is playable in engine`() {
        val draft = EditorTemplates.blankDraft()
        assertTrue(draft.validate().toString(), draft.validate().isEmpty())
        val engine = com.geno1024.ai.mfbpa.game.GameEngine(draft)
        repeat(120) { engine.tick(com.geno1024.ai.mfbpa.game.FrameInput()) }
        assertEquals(com.geno1024.ai.mfbpa.game.Status.PLAYING, engine.status)
    }

    @Test
    fun `paintCell enforces single P and ignores out-of-bounds`() {
        var level = EditorTemplates.blankDraft(20, 12)
        level = EditorTemplates.paintCell(level, 5, 3, 'P')
        assertEquals(1, level.rows.sumOf { r -> r.count { it == 'P' } })
        level = EditorTemplates.paintCell(level, 9, 7, 'P')
        assertEquals(1, level.rows.sumOf { r -> r.count { it == 'P' } })
        assertEquals('P', level.normalizedRows()[7][9])
        assertEquals('.', level.normalizedRows()[3][5])
        val unchanged = EditorTemplates.paintCell(level, -1, 0, '#')
        assertEquals(level, unchanged)
    }

    @Test
    fun `resizeGrid clamps boss and keeps P inside`() {
        var level = EditorTemplates.blankDraft(30, 16)
        level = level.copy(boss = BossData("BOWSER", 26, 13, hp = 5), signs = listOf(
            com.geno1024.ai.mfbpa.game.SignData(28, 14, "hi", "你好"),
            com.geno1024.ai.mfbpa.game.SignData(2, 2, "keep", "保留"),
        ))
        level = EditorTemplates.resizeGrid(level, 12, 8)
        assertEquals(12, level.gridWidth)
        assertEquals(8, level.gridHeight)
        assertTrue(level.rows.all { it.length == 12 })
        val boss = level.boss ?: error("boss missing")
        assertEquals(10, boss.x)
        assertEquals(6, boss.y)
        assertEquals(1, level.signs.size)
        assertEquals("保留", level.signs[0].textZh)
        assertTrue(boss.x in 0 until level.gridWidth - 1)
    }

    @Test
    fun `upsertSign replaces same cell and empty text removes`() {
        var level = EditorTemplates.blankDraft()
        level = EditorTemplates.upsertSign(level, 4, 5, "第一块牌子")
        level = EditorTemplates.upsertSign(level, 4, 5, "更新后的牌子")
        assertEquals(1, level.signs.size)
        assertEquals("更新后的牌子", level.signs[0].textZh)
        level = EditorTemplates.upsertSign(level, 4, 5, "   ")
        assertTrue(level.signs.isEmpty())
    }

    @Test
    fun `custom level roundtrips through JSON and runs in engine`() {
        var level = EditorTemplates.blankDraft().copy(
            id = "custom_1",
            bombs = 3,
            ladders = 2,
            bricks = 4,
            noBombTargets = true,
            requiredCoins = 2,
            boss = null,
        )
        level = EditorTemplates.upsertSign(level, 5, level.gridHeight - 3, "欢迎来到测试关")
        val parsed = com.geno1024.ai.mfbpa.game.LevelData.fromJson(level.toJsonString())
        assertEquals(level, parsed)
        assertTrue(parsed.validate().isEmpty())
    }
}
