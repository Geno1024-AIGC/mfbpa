package com.geno1024.ai.mfbpa.game

import com.geno1024.ai.mfbpa.game.campaign.Campaign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Test-only driver that plays levels exclusively through the public
 * [GameEngine.tick] + [FrameInput] API (no internal state mutation).
 */
private class CampaignDriver(val eng: GameEngine) {
    fun context(): String =
        "${eng.level.id} status=${eng.status} pos=(${eng.marioX},${eng.marioY}) death=${eng.deathReason} " +
            "targets=${eng.remainingTargets} b/l/br=${eng.bombsLeft}/${eng.laddersLeft}/${eng.bricksLeft} tick=${eng.tickCount}"

    fun assertAlive() {
        assertTrue("Mario died or left PLAYING unexpectedly: ${context()}", eng.status == Status.PLAYING)
    }

    fun hold(input: FrameInput, ticks: Int) {
        repeat(ticks) {
            if (eng.status != Status.PLAYING) return
            eng.tick(input)
        }
    }

    fun idle(ticks: Int) = hold(FrameInput(), ticks)

    private fun anyBlockFalling(): Boolean {
        for (i in eng.blocks.indices) {
            if (eng.blocks[i] == BlockKind.NONE || eng.placedBrick[i]) continue
            if (i + eng.width >= eng.terrain.size) continue
            val belowT = eng.terrain[i + eng.width]
            val supported = belowT == Tile.SOLID || belowT == Tile.STEEL ||
                belowT == Tile.CANNON_L || belowT == Tile.CANNON_R ||
                (belowT == Tile.GATE && !eng.gatesOpen) ||
                eng.blocks[i + eng.width] != BlockKind.NONE
            if (!supported) return true
        }
        return false
    }

    /** Idle until Mario and all loose blocks come to rest (handles multi-cell falls and sinking). */
    fun settle(maxTicks: Int = 180) {
        var lastX = Int.MIN_VALUE
        var lastY = Int.MIN_VALUE
        var stable = 0
        repeat(maxTicks) {
            if (eng.status != Status.PLAYING) return
            if (eng.marioX == lastX && eng.marioY == lastY) stable++ else stable = 0
            if (stable >= 12 && !anyBlockFalling()) return
            lastX = eng.marioX
            lastY = eng.marioY
            eng.tick(FrameInput())
        }
    }

    fun assertWon() {
        assertEquals("Expected WON but got ${context()} wood=${woodCells()}", Status.WON, eng.status)
    }


    fun bomb() {
        if (eng.status == Status.PLAYING) eng.tick(FrameInput(bomb = true))
    }

    fun ladder(down: Boolean = false) {
        if (eng.status == Status.PLAYING) eng.tick(FrameInput(ladder = true, down = down))
    }

    fun brick(down: Boolean = false) {
        if (eng.status == Status.PLAYING) eng.tick(FrameInput(brick = true, down = down))
    }

    fun walkToX(target: Int, maxTicks: Int = 900) {
        var t = 0
        while (eng.marioX != target && eng.status == Status.PLAYING && t < maxTicks) {
            eng.tick(FrameInput(left = eng.marioX > target, right = eng.marioX < target))
            t++
        }
        assertTrue("walkToX($target) timed out: ${context()}", eng.marioX == target || eng.status != Status.PLAYING)
        settle()
    }

    fun climbToY(targetY: Int, maxTicks: Int = 900) {
        var t = 0
        while (eng.marioY != targetY && eng.status == Status.PLAYING && t < maxTicks) {
            eng.tick(FrameInput(up = eng.marioY > targetY, down = eng.marioY < targetY))
            t++
        }
        assertTrue("climbToY($targetY) timed out: ${context()}", eng.marioY == targetY || eng.status != Status.PLAYING)
        settle()
    }

    /** Climbs a (possibly broken/short) ladder upward to targetY, placing neutral rungs when stuck hanging. */
    fun climbAndExtendTo(targetY: Int) {
        var guard = 0
        while (eng.marioY > targetY && eng.status == Status.PLAYING && guard < 60) {
            guard++
            val beforeY = eng.marioY
            hold(FrameInput(up = true), 12)
            if (eng.status == Status.PLAYING && eng.marioY == beforeY && eng.marioY > targetY) {
                ladder(down = false)
                idle(6)
            }
        }
        assertTrue("climbAndExtendTo($targetY) failed: ${context()}", eng.marioY <= targetY || eng.status != Status.PLAYING)
        settle()
    }

    /** Steps exactly one horizontal cell in [dir] and waits for cooldown/settle. */
    fun stepOne(dir: Int) {
        val startX = eng.marioX
        var t = 0
        while (eng.marioX == startX && eng.status == Status.PLAYING && t < 60) {
            eng.tick(if (dir > 0) FrameInput(right = true) else FrameInput(left = true))
            t++
        }
        settle()
    }

    /** Lays flush Down+Brick floor across moat [x0..x1] while walking right onto far pier. */
    fun crossMoatRight(x0: Int, x1: Int) {
        walkToX(x0 - 1)
        val beforeBricks = eng.bricksLeft
        repeat(x1 - x0 + 1) {
            brick(down = true)
            stepOne(1)
        }
        assertEquals("moat bridge should cost exact width", beforeBricks - (x1 - x0 + 1), eng.bricksLeft)
        walkToX(x1 + 1)
        assertAlive()
    }

    fun woodCells(): List<Cell> {
        val out = ArrayList<Cell>()
        for (y in 0 until eng.height) for (x in 0 until eng.width) {
            if (eng.blocks[y * eng.width + x] == BlockKind.WOOD) out += Cell(x, y)
        }
        return out
    }

    fun blockAt(x: Int, y: Int): Int = eng.blocks[y * eng.width + x]

    fun terrainAt(x: Int, y: Int): Int = eng.terrain[y * eng.width + x]

    /**
     * cannonSwitchGate helper: parks at (switchX - 1, switchStandY), waits for gate to be closed
     * with a full quiet window ahead (immediately when withCannon=false), bombs the switch so
     * gatesOpen flips to true permanently, then escapes down ladderX to the floor.
     */
    fun freezeSwitchOpen(withCannon: Boolean, switchX: Int = 6, switchStandY: Int = 5, ladderX: Int = 2) {
        walkToX(ladderX)
        climbToY(switchStandY)
        walkToX(switchX - 1)
        assertEquals(switchX - 1, eng.marioX)
        if (withCannon) {
            var t = 0
            while (!eng.gatesOpen && eng.status == Status.PLAYING && t < 1200) {
                eng.tick(FrameInput())
                t++
            }
            assertTrue("cannon never opened gate: ${context()}", eng.gatesOpen)
            t = 0
            while (eng.gatesOpen && eng.status == Status.PLAYING && t < 1200) {
                eng.tick(FrameInput())
                t++
            }
            assertTrue("gate never closed again: ${context()}", !eng.gatesOpen)
        } else {
            assertTrue("expected initially closed gate", !eng.gatesOpen)
        }
        bomb()
        walkToX(ladderX)
        climbToY(10)
        walkToX(4)
        idle(130)
        assertTrue("expected gate frozen OPEN after breaking switch: ${context()}", eng.gatesOpen)
        assertEquals(Tile.SWITCH_BROKEN, terrainAt(switchX, switchStandY))
        idle(450)
        assertTrue("frozen gate must stay open", eng.gatesOpen)
        assertAlive()
    }

    /** Boss arena helper: bombs from (boss.x - 2, floor row) between bursts, retreating to (15, 8). */
    fun killBossByBombs() {
        val boss = eng.level.boss!!
        val ladderX = 15
        val floorY = boss.y + 1
        val safeY = boss.y - 2 // above both bolt rows (boss.y and boss.y + 1)
        val bombX = boss.x - 2
        val period = boss.periodTicks
        repeat(boss.hp) {
            if (eng.status != Status.PLAYING) return@repeat
            if (eng.marioX != ladderX || eng.marioY > safeY) {
                walkToX(ladderX)
                climbToY(safeY)
            }
            var waited = 0
            while (eng.status == Status.PLAYING && waited < 3000) {
                val phase = eng.tickCount % period
                if (eng.projectiles.isEmpty() && eng.bossInvulnTicks == 0 && phase in 80 until (period - 130)) break
                eng.tick(FrameInput())
                waited++
            }
            val hpBefore = eng.bossHp
            climbToY(floorY)
            walkToX(bombX)
            bomb()
            walkToX(ladderX)
            climbToY(safeY)
            var t = 0
            while (eng.bossHp == hpBefore && eng.status == Status.PLAYING && t < 260) {
                eng.tick(FrameInput())
                t++
            }
            assertTrue("Boss HP did not drop from $hpBefore: ${context()}", eng.bossHp < hpBefore)
        }
        assertTrue("Boss not defeated: ${context()}", eng.bossDefeated)
        assertWon()
    }
}

class CampaignTest {

    @Test
    fun `campaign has exact 101 world map levels with valid data`() {
        val levels = Campaign.levels
        assertEquals(101, levels.size)
        assertEquals(101, levels.map { it.id }.toSet().size)
        assertEquals(WorldMap.nodes.map { it.id }.toSet(), levels.map { it.id }.toSet())
        assertEquals(77, WorldMap.mainOrder.size)
        assertTrue(levels.take(77).map { it.id }.toSet() == WorldMap.mainOrder.toSet())
        assertFalse("1-23 must never exist", Campaign.byId.containsKey("1-23"))
        assertFalse("2-26 must never exist", Campaign.byId.containsKey("2-26"))
        assertFalse("3-19 must never exist", Campaign.byId.containsKey("3-19"))
        assertFalse("4-13 must never exist", Campaign.byId.containsKey("4-13"))

        for (lv in levels) {
            assertTrue("validate failed for ${lv.id}: ${lv.validate()}", lv.validate().isEmpty())
            assertTrue("${lv.id} width ${lv.gridWidth}", lv.gridWidth in 20..32)
            assertTrue("${lv.id} height ${lv.gridHeight}", lv.gridHeight in 12..16)
            lv.warpTo?.let { target ->
                assertNotNull("${lv.id} warp target $target missing", Campaign.byId[target])
            }
        }
    }

    @Test
    fun `all 101 levels survive 60 idle ticks at spawn`() {
        for (lv in Campaign.levels) {
            val eng = GameEngine(lv)
            repeat(60) {
                if (eng.status == Status.PLAYING) eng.tick(FrameInput())
            }
            assertTrue(
                "60-tick idle survival failed for ${lv.id}: status=${eng.status} death=${eng.deathReason} pos=(${eng.marioX},${eng.marioY})",
                eng.status == Status.PLAYING,
            )
        }
    }

    @Test
    fun `known flags inventories bosses and warpship rules match design`() {
        assertTrue(Campaign.get("1-9")!!.noBombTargets)
        assertTrue(Campaign.get("2-14")!!.noBombTargets)
        assertTrue(Campaign.get("1-15")!!.hints.isNotEmpty() || Campaign.get("1-15")!!.signs.isNotEmpty())
        assertEquals(Theme.ICE, Campaign.get("2-1")!!.theme)
        assertEquals(Theme.SKY, Campaign.get("3-1")!!.theme)

        val c1 = Campaign.get("C-1")!!
        assertEquals(4, c1.ladders)
        assertEquals(30, c1.bricks)
        val c2 = Campaign.get("C-2")!!
        assertEquals(0, c2.ladders)
        assertEquals(40, c2.bricks)
        assertEquals(40, Campaign.get("C-3")!!.bricks)
        val c4 = Campaign.get("C-4")!!
        assertEquals(1, c4.ladders)
        assertEquals(40, c4.bricks)
        assertEquals(2, Campaign.get("C-5")!!.ladders)
        assertEquals(40, Campaign.get("C-5")!!.bricks)
        assertEquals(10, Campaign.get("C-6")!!.ladders)
        assertEquals(40, Campaign.get("C-6")!!.bricks)
        assertEquals(16, Campaign.get("C-7")!!.ladders)
        assertEquals(6, Campaign.get("C-7")!!.bricks)

        for (z in listOf("Z-1", "Z-2", "Z-3")) {
            val lv = Campaign.get(z)!!
            assertEquals(Theme.SHIP, lv.theme)
            assertEquals(0, GameEngine(lv).targetTotal)
            assertNotNull(lv.warpUnlocks)
            assertEquals(lv.warpTo, lv.warpUnlocks)
            assertTrue(lv.timeLimitSec > 0)
            assertTrue(lv.signs.any { it.textZh.contains("变绿") && it.textZh.contains("亲自通关") })
        }
        assertEquals("1-20", Campaign.get("Z-1")!!.warpUnlocks)
        assertEquals("3-1", Campaign.get("Z-2")!!.warpUnlocks)
        assertEquals("3-15", Campaign.get("Z-3")!!.warpUnlocks)
        assertEquals("Z-1", Campaign.get("1-7")!!.warpTo)
        assertEquals("Z-2", Campaign.get("2-3")!!.warpTo)
        assertEquals("Z-3", Campaign.get("3-4")!!.warpTo)

        val b1 = Campaign.get("1-22")!!.boss!!
        assertEquals("KAMEK", b1.type)
        assertEquals(2, b1.hp)
        val b3 = Campaign.get("3-18")!!.boss!!
        assertEquals(3, b3.hp)
        assertTrue(b3.periodTicks >= 200)
        val b4 = Campaign.get("4-12")!!.boss!!
        assertEquals("BOWSER", b4.type)
        assertEquals(5, b4.hp)
        assertTrue(b4.periodTicks >= 240)
        assertTrue(Campaign.get("3-5")!!.normalizedRows().joinToString("").contains('I'))
        assertFalse(Campaign.get("3-5")!!.noBombTargets)
    }

    // ---------- Island 1 scripts ----------

    private fun clearTwoTierRight(eng: GameEngine, ladderX: Int, ledgeStandY: Int) {
        val s = CampaignDriver(eng)
        s.walkToX(20)
        assertEquals("floor W should sink first: ${s.context()}", 1, eng.remainingTargets)
        s.walkToX(ladderX)
        s.climbToY(ledgeStandY)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `1-1 first push clears`() {
        val eng = GameEngine(Campaign.get("1-1")!!)
        clearTwoTierRight(eng, ladderX = 5, ledgeStandY = 6)
    }

    @Test
    fun `1-2 two bays clears`() {
        val eng = GameEngine(Campaign.get("1-2")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3) // push left W (5,10) into left bay
        assertEquals(1, eng.remainingTargets)
        s.walkToX(12)
        s.climbToY(6)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `1-3 bomb lesson clears with two bombs`() {
        val eng = GameEngine(Campaign.get("1-3")!!)
        val s = CampaignDriver(eng)
        s.walkToX(10)
        s.bomb()
        s.walkToX(5)
        s.idle(120)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(16)
        s.bomb()
        s.walkToX(11)
        s.idle(120)
        s.assertWon()
    }

    @Test
    fun `1-4 ladder extension reaches high ledge`() {
        val eng = GameEngine(Campaign.get("1-4")!!)
        val s = CampaignDriver(eng)
        s.walkToX(20) // floor W pushed into right sea
        s.walkToX(9)
        s.climbAndExtendTo(5)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `1-5 branch sign clears`() {
        val eng = GameEngine(Campaign.get("1-5")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        s.walkToX(20)
        s.walkToX(7)
        s.climbToY(6)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `1-6 brick bridge crosses moat with exact 5 bricks`() {
        val eng = GameEngine(Campaign.get("1-6")!!)
        val s = CampaignDriver(eng)
        s.walkToX(6)
        s.walkToX(3)
        assertEquals(1, eng.remainingTargets)
        s.crossMoatRight(10, 14)
        s.walkToX(20)
        s.assertWon()
        // Started with 10, placed 5, picked up 1 brick item at (16,10) -> 6 left.
        assertEquals(6, eng.bricksLeft)
    }

    @Test
    fun `1-7 normal clear and warp ring to Z-1 both work`() {
        val clearEng = GameEngine(Campaign.get("1-7")!!)
        val cs = CampaignDriver(clearEng)
        cs.walkToX(4) // ladder cell between left wall and W(3,10)
        cs.walkToX(3)
        cs.walkToX(2) // pushes W into left bay column 1
        assertEquals(1, clearEng.remainingTargets)
        cs.walkToX(24) // pushes W(10,10) right into right sea bay x=25
        assertEquals(Status.WON, clearEng.status)

        val warpEng = GameEngine(Campaign.get("1-7")!!)
        val ws = CampaignDriver(warpEng)
        ws.walkToX(4)
        ws.climbToY(5)
        ws.walkToX(13)
        ws.walkToX(19) // down treads onto hidden ring (19,8)
        assertEquals(Status.WARPED, warpEng.status)
        assertEquals("Z-1", warpEng.warpTargetId)
    }

    @Test
    fun `1-8 two decks clears`() {
        val eng = GameEngine(Campaign.get("1-8")!!)
        clearTwoTierRight(eng, ladderX = 5, ledgeStandY = 6)
    }

    @Test
    fun `1-9 no bomb targets pushes all three W into bays`() {
        val eng = GameEngine(Campaign.get("1-9")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        s.walkToX(20)
        s.walkToX(6)
        s.climbToY(5)
        s.walkToX(20)
        s.assertWon()
        assertEquals(eng.level.bombs, eng.bombsLeft)
    }

    @Test
    fun `1-10 mix and match bridge and push clears`() {
        val eng = GameEngine(Campaign.get("1-10")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        s.crossMoatRight(11, 13)
        s.walkToX(20)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(14)
        s.climbToY(5)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `1-13 switch freeze keeps gate open permanently`() {
        val eng = GameEngine(Campaign.get("1-13")!!)
        val s = CampaignDriver(eng)
        s.freezeSwitchOpen(withCannon = true)
        // Clear floor W(9,10) with a bomb (noBombTargets=false), then push W(19,10) right through open gate.
        s.walkToX(8)
        s.bomb()
        s.walkToX(4)
        s.idle(125)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(21)
        s.assertWon()
    }

    @Test
    fun `1-15 wedge head support and stack clear`() {
        val eng = GameEngine(Campaign.get("1-15")!!)
        val s = CampaignDriver(eng)
        s.walkToX(11)
        s.stepOne(1) // push lower W right under upper W
        assertEquals(12, eng.marioX)
        s.idle(40)
        s.assertAlive()
        assertEquals(BlockKind.WOOD, s.blockAt(12, 9)) // held on Mario's head
        s.walkToX(8)
        s.settle()
        // Stack now rests on floor around x=12..13; clear with bombs from safe distance.
        repeat(4) {
            if (eng.remainingTargets > 1 && eng.status == Status.PLAYING) {
                val w = s.woodCells().filter { it.y == 10 }.minByOrNull { it.x }!!
                s.walkToX(w.x - 2)
                s.bomb()
                s.walkToX(maxOf(3, w.x - 5))
                s.idle(125)
            }
        }
        assertEquals("two stacked W cleared, one right W left: ${s.context()}", 1, eng.remainingTargets)
        s.walkToX(17)
        s.bomb()
        s.walkToX(11)
        s.idle(125)
        s.assertWon()
    }

    @Test
    fun `1-18 two moats bridges and pushes`() {
        val eng = GameEngine(Campaign.get("1-18")!!)
        val s = CampaignDriver(eng)
        s.walkToX(6) // push left W into moat 7..10
        assertEquals(2, eng.remainingTargets)
        s.crossMoatRight(7, 10)
        s.walkToX(15) // push middle W into moat 16..19
        assertEquals(1, eng.remainingTargets)
        s.crossMoatRight(16, 19)
        s.walkToX(23) // push right W into right sea
        s.assertWon()
        assertEquals(4, eng.bricksLeft) // 12 - 4 - 4 = 4
    }

    @Test
    fun `1-19 ice blocks are optional non targets`() {
        val eng = GameEngine(Campaign.get("1-19")!!)
        val s = CampaignDriver(eng)
        assertEquals(2, eng.targetTotal)
        s.walkToX(20)
        s.walkToX(6)
        s.climbToY(5)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `1-20 island finale clears`() {
        val eng = GameEngine(Campaign.get("1-20")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        s.climbToY(5)
        s.walkToX(10) // push left-ledge W into central moat, Mario stops at ledge edge x=10
        assertEquals(2, eng.remainingTargets)
        s.walkToX(3)
        s.climbToY(10)
        s.crossMoatRight(11, 13)
        s.walkToX(20)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(14)
        s.climbToY(5)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `1-22 Kamek boss defeated and dispels W`() {
        val eng = GameEngine(Campaign.get("1-22")!!)
        CampaignDriver(eng).killBossByBombs()
        assertTrue(eng.bossDefeated)
        assertEquals(0, eng.remainingTargets)
    }

    // ---------- Island 2 scripts ----------

    @Test
    fun `2-3 neutral brick staircase warps to Z-2 and resume dialog works`() {
        val eng = GameEngine(Campaign.get("2-3")!!)
        val s = CampaignDriver(eng)
        s.walkToX(12)
        repeat(5) {
            if (eng.status == Status.PLAYING) {
                s.brick(down = false)
                s.idle(10)
            }
        }
        assertEquals(Status.WARPED, eng.status)
        assertEquals("Z-2", eng.warpTargetId)
        assertEquals(9, eng.bricksLeft)
        // Resume playing current level via public API.
        eng.resumeAfterWarpDialog()
        assertEquals(Status.PLAYING, eng.status)
        s.idle(20)
        assertEquals("ring cooldown prevents immediate re-warp", Status.PLAYING, eng.status)
        s.idle(120) // still standing on ring after cooldown -> warps again
        assertEquals("standing on ring after cooldown warps again", Status.WARPED, eng.status)

        // Fresh run without touching ring clears normally by pushing both W into side seas.
        val clearEng = GameEngine(Campaign.get("2-3")!!)
        val cs = CampaignDriver(clearEng)
        cs.walkToX(3) // push W(4,10) left into left bay
        assertEquals(1, clearEng.remainingTargets)
        cs.walkToX(21) // push W(20,10) right into right bay
        cs.assertWon()
    }

    @Test
    fun `2-10 crystal switch gate frozen and cleared`() {
        val eng = GameEngine(Campaign.get("2-10")!!)
        val s = CampaignDriver(eng)
        s.freezeSwitchOpen(withCannon = true)
        s.walkToX(8)
        s.bomb()
        s.walkToX(4)
        s.idle(125)
        s.walkToX(21)
        s.assertWon()
    }

    @Test
    fun `2-14 do not bomb magic clears by pushing only`() {
        val eng = GameEngine(Campaign.get("2-14")!!)
        val s = CampaignDriver(eng)
        assertTrue(eng.level.noBombTargets)
        s.walkToX(3)
        s.walkToX(20)
        s.walkToX(6)
        s.climbToY(5)
        s.walkToX(20)
        s.assertWon()
        assertEquals(eng.level.bombs, eng.bombsLeft)
    }

    @Test
    fun `2-23 hedgehog crate squash plus switch gate`() {
        val eng = GameEngine(Campaign.get("2-23")!!)
        val s = CampaignDriver(eng)
        assertTrue("hedgehog starts in pen", eng.hedgehogs.size == 1)
        // 1) Squash hedgehog with crate on pen row 8.
        s.walkToX(8)
        s.climbToY(8)
        s.walkToX(11)
        assertTrue("hedgehog squashed by crate against bumper: ${s.context()}", eng.hedgehogs.isEmpty())
        s.walkToX(8)
        s.climbToY(10)
        // 2) Freeze switch open.
        s.freezeSwitchOpen(withCannon = true)
        // 3) Clear W(10,10) by bomb then push W(19,10) right through open gate.
        s.walkToX(9)
        s.bomb()
        s.walkToX(4)
        s.idle(125)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(21)
        s.assertWon()
    }

    // ---------- Island 3 & 4 scripts ----------

    @Test
    fun `3-4 hidden tower drop warps to Z-3`() {
        val eng = GameEngine(Campaign.get("3-4")!!)
        val s = CampaignDriver(eng)
        s.walkToX(21)
        s.climbToY(2)
        s.walkToX(24) // walk across pillar top and drop into hidden nook
        assertEquals("landed in hidden nook at row 7: ${s.context()}", 7, eng.marioY)
        s.walkToX(25)
        assertEquals(Status.WARPED, eng.status)
        assertEquals("Z-3", eng.warpTargetId)
    }

    @Test
    fun `3-5 iron blocks cannot be bombed so route over overpass`() {
        val eng = GameEngine(Campaign.get("3-5")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3) // push W1 left into bay
        assertEquals(1, eng.remainingTargets)
        s.walkToX(7)
        s.climbToY(6)
        s.walkToX(15) // cross overpass above iron wall
        s.climbToY(10)
        s.walkToX(20) // push W2 right into sea
        s.assertWon()
        assertEquals(BlockKind.IRON, s.blockAt(11, 10))
        assertEquals(BlockKind.IRON, s.blockAt(11, 9))
        assertEquals(eng.level.bombs, eng.bombsLeft)
    }

    @Test
    fun `3-8 short ladder chain extended to sky ledge`() {
        val eng = GameEngine(Campaign.get("3-8")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3) // push W(4,10) left into left bay
        s.walkToX(9)
        s.climbAndExtendTo(6)
        s.walkToX(20)
        s.assertWon()
        assertTrue("ladder extensions within budget: ${s.context()}", eng.laddersLeft >= 5)
    }

    @Test
    fun `3-18 Kamek sky boss defeated`() {
        val eng = GameEngine(Campaign.get("3-18")!!)
        CampaignDriver(eng).killBossByBombs()
    }

    @Test
    fun `4-2 lava bridge uses lava safe flush bricks`() {
        val eng = GameEngine(Campaign.get("4-2")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3) // push left W into left lava bay col 2 (pier starts at 3)
        assertEquals(1, eng.remainingTargets)
        s.crossMoatRight(10, 13) // 4 lava bridge bricks
        s.walkToX(20) // collects +1 brick at x=15 and pushes right W into lava
        s.assertWon()
        assertEquals(10 - 4 + 1, eng.bricksLeft)
    }

    @Test
    fun `4-5 double magma moats clears`() {
        val eng = GameEngine(Campaign.get("4-5")!!)
        val s = CampaignDriver(eng)
        s.walkToX(6)
        s.crossMoatRight(7, 10)
        s.walkToX(15)
        s.crossMoatRight(16, 19)
        s.walkToX(23)
        s.assertWon()
        assertEquals(14 - 8, eng.bricksLeft)
    }

    @Test
    fun `4-7 dodge cannon barrage and finish with unused bricks`() {
        val eng = GameEngine(Campaign.get("4-7")!!)
        val s = CampaignDriver(eng)
        val bricksAtStart = eng.level.bricks
        // Bomb center W(12,10) from left, then push outer two W into left/right lava.
        s.walkToX(11)
        s.bomb()
        s.walkToX(7)
        s.idle(125)
        assertEquals(2, eng.remainingTargets)
        s.walkToX(2) // push left W into lava col 1, Mario stops on pier col 2
        assertEquals(1, eng.remainingTargets)
        s.walkToX(21) // cross sheltered floor and push right W into lava col 22
        s.assertWon()
        assertTrue("should not spend placed bricks: ${s.context()}", eng.bricksLeft >= bricksAtStart)
    }

    @Test
    fun `4-12 Bowser boss hp 5 dispels remaining W with events`() {
        val eng = GameEngine(Campaign.get("4-12")!!)
        eng.drainEvents()
        CampaignDriver(eng).killBossByBombs()
        val events = eng.drainEvents()
        assertTrue("expected Dispelled event", events.any { it is GameEvent.Dispelled })
        val win = events.filterIsInstance<GameEvent.Win>().lastOrNull()
        assertNotNull(win)
        assertTrue(win!!.bossDefeated)
    }

    // ---------- Branch & special-rule scripts ----------

    @Test
    fun `branch edges and no-bomb-target flags are consistent`() {
        fun connected(a: String, b: String) =
            WorldMap.neighbors(a).contains(b) && WorldMap.neighbors(b).contains(a)
        assertTrue(connected("1-5", "A-1"))
        assertTrue(connected("A-7", "1-14"))
        assertTrue(connected("2-6", "B-1"))
        assertTrue(connected("B-7", "2-19"))
        assertTrue(connected("3-6", "C-1"))
        assertTrue(connected("C-7", "3-16"))
        for (id in listOf("1-9", "2-14", "3-9", "A-4", "B-6")) {
            assertTrue("$id should have noBombTargets", Campaign.get(id)!!.noBombTargets)
        }
    }

    @Test
    fun `2-14 bombing forbidden magic block kills Mario`() {
        val eng = GameEngine(Campaign.get("2-14")!!)
        val s = CampaignDriver(eng)
        s.walkToX(6)
        s.bomb()
        s.idle(115)
        assertEquals(Status.DEAD, eng.status)
        assertEquals(DeathReason.BOMBED_FORBIDDEN_BLOCK, eng.deathReason)
    }

    @Test
    fun `2-20 switch without cannon opens gate permanently`() {
        val eng = GameEngine(Campaign.get("2-20")!!)
        val s = CampaignDriver(eng)
        s.freezeSwitchOpen(withCannon = false)
        s.walkToX(7)
        s.bomb()
        s.walkToX(4)
        s.idle(125)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(21)
        s.assertWon()
    }

    @Test
    fun `B-4 ice gate with 300 tick cannon freezes open`() {
        val eng = GameEngine(Campaign.get("B-4")!!)
        val s = CampaignDriver(eng)
        s.freezeSwitchOpen(withCannon = true)
        s.walkToX(7)
        s.bomb()
        s.walkToX(4)
        s.idle(125)
        s.walkToX(21)
        s.assertWon()
    }

    @Test
    fun `3-14 twin sky moats bridge 5 and 5`() {
        val eng = GameEngine(Campaign.get("3-14")!!)
        val s = CampaignDriver(eng)
        s.walkToX(7) // push W(5,10) right off pier 2..7 into moat 8..12 (M stops at x=7)
        assertEquals("left W in first moat: ${s.context()} wood=${s.woodCells()}", 2, eng.remainingTargets)
        s.crossMoatRight(8, 12)
        s.walkToX(16) // push W(14,10) right off pier 13..16 into moat 17..21
        assertEquals("middle W in second moat: ${s.context()}", 1, eng.remainingTargets)
        s.crossMoatRight(17, 21)
        s.climbToY(5) // ladder x=22 to row 5
        s.stepOne(1) // (23,5)
        s.stepOne(1) // push W(24,5)->(25,5), M at 24
        s.stepOne(1) // push W(25,5)->(26,5) into sea, M at 25 on ledge edge
        s.settle()
        s.assertWon()
        assertEquals(20 - 10, eng.bricksLeft)
    }

    @Test
    fun `A-2 branch brook gap clears`() {
        val eng = GameEngine(Campaign.get("A-2")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        assertEquals(1, eng.remainingTargets)
        s.crossMoatRight(10, 13)
        s.walkToX(20)
        s.assertWon()
        assertEquals(10 - 4, eng.bricksLeft)
    }

    @Test
    fun `B-2 ice cut moat ladder and two tiers clear`() {
        val eng = GameEngine(Campaign.get("B-2")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        assertEquals(2, eng.remainingTargets)
        s.crossMoatRight(11, 13)
        s.climbToY(5)
        s.walkToX(20)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(14)
        s.climbToY(10)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `C-1 exact inventory clears with 22 bricks and 4 ladders left`() {
        val eng = GameEngine(Campaign.get("C-1")!!)
        val s = CampaignDriver(eng)
        s.walkToX(6)
        assertEquals(2, eng.remainingTargets)
        s.crossMoatRight(7, 10)
        s.walkToX(15)
        assertEquals(1, eng.remainingTargets)
        s.crossMoatRight(16, 19)
        s.bomb()
        s.walkToX(17)
        s.idle(130)
        s.assertWon()
        assertEquals(22, eng.bricksLeft)
        assertEquals(4, eng.laddersLeft)
    }

    @Test
    fun `C-2 eighteen bricks exact bridge leaves 22 bricks and 0 ladders`() {
        val eng = GameEngine(Campaign.get("C-2")!!)
        val s = CampaignDriver(eng)
        s.crossMoatRight(4, 7)
        s.crossMoatRight(10, 15)
        s.crossMoatRight(18, 25)
        assertEquals(22, eng.bricksLeft)
        s.climbToY(6)
        s.walkToX(29)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(26)
        s.climbToY(10)
        s.walkToX(29)
        s.assertWon()
        assertEquals(22, eng.bricksLeft)
        assertEquals(0, eng.laddersLeft)
    }

    @Test
    fun `C-3 courtyard clears`() {
        val eng = GameEngine(Campaign.get("C-3")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        s.walkToX(5)
        s.climbToY(6)
        s.stepOne(1)
        s.walkToX(10)
        s.bomb()
        s.walkToX(6)
        s.idle(125)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(20)
        s.assertWon()
    }

    @Test
    fun `C-4 one ladder budget used to the last rung`() {
        val eng = GameEngine(Campaign.get("C-4")!!)
        val s = CampaignDriver(eng)
        s.walkToX(3)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(11)
        s.climbToY(6)
        s.hold(FrameInput(up = true), 12)
        assertEquals("hanging one cell above top rung: ${s.context()}", 5, eng.marioY)
        s.ladder(down = false)
        assertEquals("exactly one ladder spent", 0, eng.laddersLeft)
        s.climbToY(4)
        assertEquals(4, eng.marioY)
        s.stepOne(1)
        assertEquals(12, eng.marioX)
        s.walkToX(20)
        s.assertWon()
        assertEquals(0, eng.laddersLeft)
        assertEquals(40, eng.bricksLeft)
    }

    @Test
    fun `C-5 two ladders on two shafts exact`() {
        val eng = GameEngine(Campaign.get("C-5")!!)
        val s = CampaignDriver(eng)
        s.walkToX(9)
        s.climbToY(7)
        s.climbAndExtendTo(5)
        s.stepOne(-1)
        assertEquals(8, eng.marioX)
        s.walkToX(3)
        assertEquals(1, eng.remainingTargets)
        s.walkToX(8)
        s.walkToX(9)
        s.climbToY(10)
        s.walkToX(13)
        s.climbToY(6)
        s.climbAndExtendTo(4)
        s.stepOne(1)
        assertEquals(14, eng.marioX)
        s.walkToX(20)
        s.assertWon()
        assertEquals(0, eng.laddersLeft)
    }

    @Test
    fun `C-6 scaffold skyline within 10 ladders`() {
        val eng = GameEngine(Campaign.get("C-6")!!)
        val s = CampaignDriver(eng)
        s.walkToX(4) // M starts at (9,10) right of W(5,10): push W left to col 3 lava, M stops at pier edge x=4
        assertEquals("floor W sunk: ${s.context()}", 2, eng.remainingTargets)
        s.walkToX(7)
        s.climbAndExtendTo(6)
        s.stepOne(-1)
        s.walkToX(2)
        assertEquals("left ledge W sunk: ${s.context()} wood=${s.woodCells()}", 1, eng.remainingTargets)
        s.walkToX(6)
        s.walkToX(7)
        s.climbToY(10)
        s.walkToX(18)
        s.climbAndExtendTo(5)
        s.stepOne(1)
        s.walkToX(23)
        s.assertWon()
        assertTrue("ladders within 10 budget: ${eng.laddersLeft}", eng.laddersLeft >= 5)
    }

    @Test
    fun `C-7 tower of rungs within 16 ladders and zero bricks`() {
        val eng = GameEngine(Campaign.get("C-7")!!)
        val s = CampaignDriver(eng)
        s.walkToX(6)
        s.climbAndExtendTo(3)
        s.stepOne(-1)
        s.walkToX(2)
        assertEquals("left cap W sunk: ${s.context()}", 1, eng.remainingTargets)
        s.walkToX(6)
        s.climbToY(10)
        s.walkToX(19)
        s.climbAndExtendTo(2)
        s.stepOne(1)
        s.walkToX(23)
        s.assertWon()
        assertEquals("no bricks needed on C-7", 6, eng.bricksLeft)
    }

    // ---------- Warpship timed runs + skip progression ----------

    @Test
    fun `warpships Z-1 Z-2 Z-3 beat time limits and grant green skips without clearing them`() {
        val cases = listOf(
            Triple("Z-1", "1-20", "1-7"),
            Triple("Z-2", "3-1", "2-3"),
            Triple("Z-3", "3-15", "3-4"),
        )
        for ((zId, dest, origin) in cases) {
            val lv = Campaign.get(zId)!!
            val eng = GameEngine(lv)
            val s = CampaignDriver(eng)
            when (zId) {
                "Z-1" -> {
                    s.walkToX(4)
                    s.climbToY(7)
                    s.walkToX(9)
                    s.climbToY(3)
                    s.walkToX(23)
                }
                "Z-2" -> {
                    s.walkToX(5)
                    s.climbToY(8)
                    s.walkToX(22)
                    s.climbToY(4)
                    s.walkToX(6)
                }
                "Z-3" -> {
                    s.walkToX(15)
                    s.climbToY(4)
                    s.walkToX(26)
                }
            }
            assertEquals("$zId should WARP at ring: ${s.context()}", Status.WARPED, eng.status)
            assertEquals(dest, eng.warpTargetId)
            assertTrue("$zId elapsed ${eng.tickCount} exceeds limit ${lv.timeLimitSec * 60}",
                eng.tickCount < lv.timeLimitSec * 60)

            val progress = ProgressData()
            progress.discoverWarp(zId)
            progress.recordClear(lv, eng.coinsCollected)
            assertTrue(zId in progress.cleared)
            val expectedSet = WorldMap.warpUnlockSet(origin, dest)
            assertEquals(expectedSet, progress.warpGranted)
            for (id in expectedSet) {
                assertTrue("$id should be green/unlocked after $zId", id in progress.unlocked)
                assertTrue("$id must NOT be auto-cleared by $zId", id !in progress.cleared)
            }
            assertTrue(dest in progress.unlocked)
            assertFalse(dest in progress.cleared)
            assertEquals(dest, progress.cursorNode)
            assertEquals(dest, progress.lastPlayedNode)
            progress.recordClear(Campaign.get(dest)!!, 0)
            assertTrue(dest in progress.cleared)
        }
    }
}
