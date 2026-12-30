package com.geno1024.ai.mfbpa.data

import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.ProgressData
import com.geno1024.ai.mfbpa.game.WorldMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoriesHelperTest {
    @Test
    fun `progress copyOf is a deep snapshot`() {
        val p = ProgressData()
        p.cleared += "1-1"
        p.warpGranted += "1-2"
        p.discoveredWarps += "Z-1"
        p.bestCoins["1-1"] = 3
        val copy = ProgressRepository.copyOf(p)
        copy.cleared += "1-2"
        copy.bestCoins["1-1"] = 99
        assertFalse("1-2" in p.cleared)
        assertEquals(3, p.bestCoins["1-1"])
        assertEquals(p.unlocked, ProgressRepository.copyOf(p).unlocked)
    }

    @Test
    fun `effectiveUnlocked respects free select except for hidden warpships`() {
        val p = ProgressData()
        val normal = ProgressRepository.effectiveUnlocked(p, freeSelectAll = false)
        assertEquals(setOf("1-1"), normal)

        val free = ProgressRepository.effectiveUnlocked(p, freeSelectAll = true)
        assertTrue("1-1" in free)
        assertTrue("4-12" in free)
        assertTrue("C-7" in free)
        assertFalse("hidden warpships stay hidden unless discovered", "Z-1" in free)
        assertTrue(WorldMap.isWarpNode("Z-2"))
    }

    @Test
    fun `sanitizeId strips unsafe characters and never returns blank`() {
        assertEquals("My_Level", CustomLevelStore.sanitizeId("  My Level!  "))
        assertEquals("custom", CustomLevelStore.sanitizeId("///"))
        assertEquals("custom", CustomLevelStore.sanitizeId(""))
        assertTrue(CustomLevelStore.sanitizeId("a".repeat(60)).length <= 24)
        val sanitized = CustomLevelStore.sanitizeId("../etc/passwd")
        assertFalse("/" in sanitized)
        assertFalse(".." in sanitized)
    }

    @Test
    fun `custom level JSON roundtrip preserves boss signs and grid`() {
        val base = com.geno1024.ai.mfbpa.game.campaign.Campaign.get("1-22")!!
        val parsed = LevelData.fromJson(base.toJsonString())
        assertEquals(base.id, parsed.id)
        assertEquals(base.grid, parsed.grid)
        assertEquals(base.boss, parsed.boss)
        assertEquals(base.signs, parsed.signs)
        assertTrue(parsed.validate().isEmpty())
    }
}
