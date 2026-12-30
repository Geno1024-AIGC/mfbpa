package com.geno1024.ai.mfbpa.ui

import com.geno1024.ai.mfbpa.game.DeathReason
import com.geno1024.ai.mfbpa.game.LevelData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UiTextTest {
    @Test
    fun `legend entries match LEGEND_CHARS and have unique non-blank labels`() {
        val chars = UiText.legendEntries.map { it.char }.joinToString("")
        assertEquals(LevelData.LEGEND_CHARS, chars)
        assertTrue(UiText.legendEntries.all { it.shortLabel.isNotBlank() && it.description.isNotBlank() })
        assertEquals(LevelData.LEGEND_CHARS.length, UiText.legendEntries.map { it.char }.toSet().size)
    }

    @Test
    fun `all death reasons have non-empty Chinese text`() {
        for (reason in DeathReason.entries) {
            assertTrue(reason.name, UiText.deathReasonZh(reason).isNotBlank())
        }
    }

    @Test
    fun `summarizeNodeIds compresses consecutive runs`() {
        assertEquals("1-8 ~ 1-11（共 4 关）", UiText.summarizeNodeIds(listOf("1-8", "1-10", "1-11", "1-9")))
        assertEquals(
            "1-8 ~ 1-9、1-11、2-3 ~ 2-4（共 5 关）",
            UiText.summarizeNodeIds(listOf("2-3", "1-11", "2-4", "1-8", "1-9")),
        )
        assertEquals("无", UiText.summarizeNodeIds(emptyList()))
        assertEquals("Z-1（共 1 关）", UiText.summarizeNodeIds(listOf("Z-1")))
    }

    @Test
    fun `duration formatting rounds down to tenths`() {
        assertEquals("12.5 秒", UiText.formatDurationTicks(750))
        assertEquals("0.0 秒", UiText.formatDurationTicks(0))
        assertEquals("60.0 秒", UiText.formatDurationTicks(3600))
    }
}
