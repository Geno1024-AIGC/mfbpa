package com.geno1024.ai.mfbpa.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldMapTest {

    @Test
    fun `campaign has exactly 101 original-structure levels`() {
        assertEquals(101, WorldMap.nodes.size)
        assertEquals(101, WorldMap.nodesById.size)
        assertEquals(77, WorldMap.mainOrder.size)
        assertEquals(22, (1..22).count { "1-$it" in WorldMap.nodesById })
        assertEquals(25, (1..25).count { "2-$it" in WorldMap.nodesById })
        assertEquals(18, (1..18).count { "3-$it" in WorldMap.nodesById })
        assertEquals(12, (1..12).count { "4-$it" in WorldMap.nodesById })
        assertEquals(77, WorldMap.mainOrder.distinct().size)
        assertFalse(WorldMap.mainOrder.contains("1-23"))
        assertFalse(WorldMap.mainOrder.contains("3-19"))
        for (p in listOf("A", "B", "C")) {
            for (i in 1..7) assertTrue("$p-$i" in WorldMap.nodesById)
            assertFalse("$p-8" in WorldMap.nodesById)
        }
        for (z in listOf("Z-1", "Z-2", "Z-3")) assertTrue(z in WorldMap.nodesById)

        // Known IDs from original community guide must exist.
        for (id in listOf("1-9", "1-15", "1-16", "1-19", "1-20", "2-14", "2-23", "2-24", "3-4", "3-5", "3-7", "3-8", "3-14", "3-15", "4-2", "4-5", "4-7", "4-9", "4-10", "4-11")) {
            assertTrue("missing known original level $id", id in WorldMap.nodesById)
        }
    }

    @Test
    fun `progress unlocks neighbors and persists through json`() {
        val p = ProgressData()
        assertEquals(setOf("1-1"), p.unlocked)
        val lv = LevelData.fromAscii("1-1", "t", "t", "........\n..P.W...\n########\n........")
        p.recordClear(lv, 0)
        assertTrue("1-2" in p.unlocked)
        assertTrue("1-1" in p.unlocked)
        assertFalse("1-3" in p.unlocked)

        val restored = ProgressData.fromJson(p.toJson().toString())
        assertEquals(p.cleared, restored.cleared)
        assertEquals(p.unlocked, restored.unlocked)
    }

    @Test
    fun `warpship Z-1 grants green passable span to 1-20 while 1-20 still needs clearing`() {
        val p = ProgressData()
        p.discoverWarp("Z-1")
        assertTrue("Z-1" in p.unlocked)
        val z1 = LevelData.fromAscii(
            "Z-1", "Warpship 1", "跳关船 1",
            "........\n..P..O..\n########\n........",
            timeLimitSec = 60,
            warpTo = "1-20",
            warpUnlocks = "1-20",
        )
        p.recordClear(z1, 0)
        // 1-7..1-20 all passable (green); 1-20 still not in cleared!
        for (i in 7..20) {
            assertTrue("1-$i should be passable after Z-1", "1-$i" in p.unlocked)
        }
        assertFalse("1-20" in p.cleared)
        assertTrue("1-21" !in p.unlocked)
        // Clearing 1-20 unlocks 1-21.
        val lv20 = LevelData.fromAscii("1-20", "t", "t", "........\n..P.W...\n########\n........")
        p.recordClear(lv20, 0)
        assertTrue("1-21" in p.unlocked)
    }

    @Test
    fun `warpship Z-2 skips rest of island 2 to 3-1 and Z-3 skips to 3-15`() {
        assertEquals("1-7", ProgressData.warpOriginFor("Z-1"))
        assertEquals("2-3", ProgressData.warpOriginFor("Z-2"))
        assertEquals("3-4", ProgressData.warpOriginFor("Z-3"))

        val p = ProgressData()
        val z2 = LevelData.fromAscii(
            "Z-2", "W2", "跳关船 2",
            "........\n..P..O..\n########\n........",
            timeLimitSec = 60,
            warpTo = "3-1",
            warpUnlocks = "3-1",
        )
        p.recordClear(z2, 0)
        assertTrue("2-10" in p.unlocked)
        assertTrue("2-25" in p.unlocked)
        assertTrue("3-1" in p.unlocked)
        assertFalse("3-1" in p.cleared)
        assertFalse("3-2" in p.unlocked)

        val p3 = ProgressData()
        val z3 = LevelData.fromAscii(
            "Z-3", "W3", "跳关船 3",
            "........\n..P..O..\n########\n........",
            timeLimitSec = 60,
            warpTo = "3-15",
            warpUnlocks = "3-15",
        )
        p3.recordClear(z3, 0)
        assertTrue("3-10" in p3.unlocked)
        assertTrue("3-15" in p3.unlocked)
        assertFalse("3-15" in p3.cleared)
        assertFalse("3-16" in p3.unlocked)
    }
}
