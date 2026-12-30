package com.geno1024.ai.mfbpa.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class Lvl(val w: Int, val h: Int) {
    private val g = Array(h) { CharArray(w) { '.' } }

    fun rect(x0: Int, y0: Int, x1: Int, y1: Int, ch: Char) = apply {
        for (y in y0..y1) for (x in x0..x1) if (x in 0 until w && y in 0 until h) g[y][x] = ch
    }

    fun floor(y: Int, ch: Char = '#') = rect(0, y, w - 1, y, ch)
    fun put(x: Int, y: Int, ch: Char) = apply { g[y][x] = ch }
    fun text(): String = g.joinToString("\n") { String(it) }
}

private class Script(val eng: GameEngine) {
    fun hold(input: FrameInput, ticks: Int) {
        repeat(ticks) {
            if (eng.status == Status.PLAYING) eng.tick(input)
        }
    }

    fun idle(ticks: Int) = hold(FrameInput(), ticks)
    fun stepRight(cells: Int = 1) = hold(FrameInput(right = true), GameTuning.PLAYER_STEP_TICKS * cells)
    fun stepLeft(cells: Int = 1) = hold(FrameInput(left = true), GameTuning.PLAYER_STEP_TICKS * cells)
    fun climbUp(rungs: Int = 1) = hold(FrameInput(up = true), GameTuning.PLAYER_CLIMB_TICKS * rungs)
    fun bomb() { eng.tick(FrameInput(bomb = true)) }
    fun ladder(down: Boolean = false) { eng.tick(FrameInput(ladder = true, down = down)) }
    fun brick(down: Boolean = false) { eng.tick(FrameInput(brick = true, down = down)) }

    fun walkToX(target: Int, maxTicks: Int = 600) {
        var t = 0
        while (eng.marioX != target && eng.status == Status.PLAYING && t < maxTicks) {
            eng.tick(FrameInput(left = eng.marioX > target, right = eng.marioX < target))
            t++
        }
    }
}

class GameEngineTest {

    @Test
    fun `json round trip preserves level fields`() {
        val level = LevelData.fromAscii(
            id = "custom-1",
            title = "Round Trip",
            titleZh = "往返测试",
            ascii = Lvl(20, 6)
                .rect(0, 5, 19, 5, '#')
                .put(2, 4, 'P').put(5, 4, 'W').put(8, 4, '*')
                .text(),
            theme = Theme.ICE,
            bombs = 3,
            ladders = 2,
            bricks = 5,
            requiredCoins = 1,
            noBombTargets = true,
            timeLimitSec = 90,
            warpTo = "Z-1",
            signs = listOf(SignData(2, 4, "Push!", "推砖！")),
            hints = listOf("hint1"),
            boss = BossData("KAMEK", 12, 3, periodTicks = 200, hp = 2, drops = listOf(5 to 1)),
        )
        val back = LevelData.fromJson(level.toJsonString())
        assertEquals(level.id, back.id)
        assertEquals(level.titleZh, back.titleZh)
        assertEquals(level.theme, back.theme)
        assertEquals(level.normalizedRows(), back.normalizedRows())
        assertEquals(3, back.bombs)
        assertEquals(5, back.bricks)
        assertTrue(back.noBombTargets)
        assertEquals("Z-1", back.warpTo)
        assertEquals("推砖！", back.signs.single().textZh)
        assertEquals(listOf("hint1"), back.hints)
        assertEquals(listOf(5 to 1), back.boss?.drops)
        assertTrue(back.validate().isEmpty())
    }

    @Test
    fun `push wood block into sea sinks it and wins with leftover items counted`() {
        val b = Lvl(14, 6).floor(2)
        b.rect(11, 1, 11, 2, '~') // water channel on right
        b.put(3, 1, 'P').put(4, 1, 'W')
        val eng = GameEngine(LevelData.fromAscii("1-1", "Sink", "下沉", b.text(), bombs = 2, ladders = 3, bricks = 4))
        assertEquals(1, eng.remainingTargets)
        Script(eng).hold(FrameInput(right = true), 200)
        assertEquals(0, eng.remainingTargets)
        assertEquals(Status.WON, eng.status)
        assertEquals(2, eng.bombsLeft)
        assertEquals(3, eng.laddersLeft)
        assertEquals(4, eng.bricksLeft)
    }

    @Test
    fun `mario cannot jump with up key`() {
        val b = Lvl(12, 6).floor(4).put(3, 3, 'P').put(8, 3, 'W')
        val eng = GameEngine(LevelData.fromAscii("noj", "noj", "noj", b.text()))
        val y = eng.marioY
        Script(eng).hold(FrameInput(up = true), 40)
        assertEquals(y, eng.marioY)
        assertEquals(Status.PLAYING, eng.status)
    }

    @Test
    fun `push-out wedge holds overhead block on mario head and bomb clears stack`() {
        val b = Lvl(12, 6).floor(4)
        b.put(4, 2, 'W') // overhead W directly above lower W
        b.put(3, 3, 'P').put(4, 3, 'W')
        val eng = GameEngine(LevelData.fromAscii("wedge", "wedge", "wedge", b.text(), bombs = 2))
        val s = Script(eng)

        // Mario at x=3 pushes lower W from x=4 to x=5 and steps into (4,3) on tick 1.
        s.stepRight(1)
        assertEquals(4, eng.marioX)
        assertEquals(3, eng.marioY)

        // Stand under the overhead W: it must rest on Mario's head without crushing him.
        s.idle(40)
        assertEquals(Status.PLAYING, eng.status)
        assertEquals(BlockKind.WOOD, eng.blocks[2 * eng.width + 4])

        // Plant bomb under the stack and retreat 4 cells left to x=0 (distance 4 > radius 2).
        s.bomb()
        assertEquals(1, eng.bombsLeft)
        s.stepLeft(4)
        assertEquals(0, eng.marioX)
        s.idle(150)
        assertEquals(0, eng.remainingTargets)
        assertEquals(Status.WON, eng.status)
    }

    @Test
    fun `block dropped from high above crushes mario`() {
        val b = Lvl(11, 7).floor(6).put(4, 1, 'W').put(4, 5, 'P')
        val eng = GameEngine(LevelData.fromAscii("crush", "crush", "crush", b.text(), theme = Theme.SKY))
        Script(eng).idle(120)
        assertEquals(Status.DEAD, eng.status)
        assertEquals(DeathReason.CRUSHED, eng.deathReason)
    }

    @Test
    fun `iron blocks are unpushable and bomb proof and shield blocks behind them`() {
        val b = Lvl(20, 5).floor(3)
        b.put(7, 2, 'P').put(8, 2, 'I').put(9, 2, 'W')
        val eng = GameEngine(LevelData.fromAscii("iron", "iron", "iron", b.text(), bombs = 2))
        val s = Script(eng)

        // Push against iron: cannot move or push W behind it.
        s.stepRight(1)
        assertEquals(7, eng.marioX)
        assertEquals(BlockKind.WOOD, eng.blocks[2 * eng.width + 9])

        // Bomb at x=7 has blast radius 2 -> reaches iron at x=8 (exclusive) but not W at x=9 behind iron.
        s.bomb()
        s.stepLeft(3) // Mario retreats to x=4 (3 cells from bomb, outside blast)
        assertEquals(4, eng.marioX)
        s.idle(160)
        assertEquals(Status.PLAYING, eng.status)
        assertEquals(BlockKind.IRON, eng.blocks[2 * eng.width + 8])
        assertEquals(BlockKind.WOOD, eng.blocks[2 * eng.width + 9])
        assertEquals(1, eng.remainingTargets)
    }

    @Test
    fun `noBombTargets fails level when magic wood is bombed`() {
        val b = Lvl(12, 5).floor(3).put(4, 2, 'P').put(6, 2, 'W')
        val eng = GameEngine(LevelData.fromAscii("nobomb", "nobomb", "nobomb", b.text(), bombs = 2, noBombTargets = true))
        val s = Script(eng)
        s.bomb()
        s.stepLeft(3) // retreat outside blast so only forbidden-target rule kills run
        s.idle(200)
        assertEquals(Status.DEAD, eng.status)
        assertEquals(DeathReason.BOMBED_FORBIDDEN_BLOCK, eng.deathReason)
    }

    @Test
    fun `cannonball toggles intact switch and broken switch stops toggling forever`() {
        // Cannon > at (0,1) fires along row 1 through switch s at (4,1).
        val b1 = Lvl(16, 6).floor(3)
        b1.put(0, 1, '>').put(4, 1, 's').put(9, 2, 'G').put(12, 2, 'P').put(14, 2, 'W')
        val eng = GameEngine(LevelData.fromAscii("sw1", "sw1", "sw1", b1.text(), gatesOpen = false, cannonPeriodTicks = 80))
        assertFalse(eng.gatesOpen)
        Script(eng).idle(55) // first cannonball hits switch at tick ~36
        assertTrue("cannonball should have hit switch and opened gates", eng.gatesOpen)
        Script(eng).idle(70) // second cannonball (shot at 106, hits ~116) toggles back
        assertFalse("second cannonball toggles gates back", eng.gatesOpen)

        // Bomb switch from below (Mario on row 2) and retreat along row 2, sheltered from row-1 cannon fire.
        val b2 = Lvl(16, 6).floor(3)
        b2.put(0, 1, '>').put(5, 1, 's').put(5, 2, 'P').put(9, 2, 'G').put(14, 2, 'W')
        val eng2 = GameEngine(
            LevelData.fromAscii("sw2", "sw2", "sw2", b2.text(), bombs = 2, gatesOpen = false, cannonPeriodTicks = 600),
        )
        val s2 = Script(eng2)
        s2.bomb()
        s2.stepLeft(3) // Mario now at (2,2), outside blast of bomb at (5,2)
        s2.idle(150)
        assertEquals(Status.PLAYING, eng2.status)
        assertEquals(Tile.SWITCH_BROKEN, eng2.terrain[1 * eng2.width + 5])
        assertTrue("bombing switch toggles gates open once", eng2.gatesOpen)

        // Cannonballs keep flying past broken switch along row 1, never toggling gates again.
        s2.idle(600)
        assertEquals(Status.PLAYING, eng2.status)
        assertTrue("broken switch must never toggle gates again", eng2.gatesOpen)
    }

    @Test
    fun `ladder placement and climbing reaches higher ledge and cannot climb thin air`() {
        val b = Lvl(14, 8).floor(6)
        b.rect(5, 3, 7, 3, '#') // ledge at row 3 -> standing row is row 2
        b.put(3, 5, 'P').put(11, 5, 'W')
        val eng = GameEngine(LevelData.fromAscii("lad", "lad", "lad", b.text(), ladders = 5))
        val s = Script(eng)

        s.stepRight(1) // Mario to (4,5)
        s.ladder() // ladder at (4,5)
        assertEquals(4, eng.laddersLeft)
        s.climbUp(1) // to (4,4)
        assertEquals(4, eng.marioY)

        // Without more ladder rungs above, cannot keep climbing into thin air.
        s.idle(20)
        s.climbUp(1)
        assertEquals(4, eng.marioY)

        // Place ladder at current cell, climb, repeat up to row 2, then step onto ledge.
        s.ladder()
        s.climbUp(1) // to (4,3)
        assertEquals(3, eng.marioY)
        s.ladder()
        s.climbUp(1) // to (4,2) top of ladder
        assertEquals(2, eng.marioY)
        s.stepRight(1) // step sideways onto ledge at (5,2)
        assertEquals(5, eng.marioX)
        assertEquals(2, eng.marioY)
        s.idle(30)
        assertEquals(2, eng.marioY)
        assertEquals(Status.PLAYING, eng.status)
    }

    @Test
    fun `brick stacking builds stairs bridges gap and reaches ring warp`() {
        val b = Lvl(14, 8).floor(6)
        b.rect(8, 2, 10, 2, '#') // ledge top standing row = 1
        b.put(9, 1, 'O') // warp ring on ledge
        b.put(2, 5, 'P')
        val level = LevelData.fromAscii("ring", "ring", "ring", b.text(), bricks = 6, warpTo = "Z-1")
        val eng = GameEngine(level)
        val s = Script(eng)
        assertEquals(5, eng.marioY)

        // Stack 4 bricks to climb from row 5 up to row 1 at x=6.
        repeat(4) {
            s.brick()
            s.idle(12)
        }
        assertEquals(6, eng.marioX)
        assertEquals(1, eng.marioY)

        // Bridge brick #5 at (7,1) and step up to (7,0), then walk right dropping onto ledge and ring.
        s.brick()
        s.idle(12)
        assertEquals(1, eng.bricksLeft)
        s.hold(FrameInput(right = true), 80)
        assertEquals(Status.WARPED, eng.status)
        assertEquals("Z-1", eng.warpTargetId)

        // Verify resume option returns to PLAYING with cooldown.
        eng.resumeAfterWarpDialog()
        assertEquals(Status.PLAYING, eng.status)
    }

    @Test
    fun `bombing boss twice defeats him dispels magic wood and wins`() {
        val b = Lvl(20, 7).floor(5)
        b.put(3, 4, 'P').put(17, 4, 'W')
        val level = LevelData.fromAscii(
            "boss", "boss", "boss", b.text(),
            bombs = 10,
            boss = BossData("KAMEK", 14, 3, periodTicks = 100000, hp = 2, drops = emptyList()),
        )
        val eng = GameEngine(level)
        val s = Script(eng)

        repeat(2) {
            s.walkToX(12)
            assertEquals(12, eng.marioX)
            s.bomb() // bomb at x=12, blast reaches x=14 (boss footprint)
            s.stepLeft(4) // retreat to x=8
            s.idle(150)
        }
        assertTrue("boss should be defeated, hp=${eng.bossHp}", eng.bossDefeated)
        assertEquals(0, eng.remainingTargets)
        assertEquals(Status.WON, eng.status)
    }

    @Test
    fun `hedgehog patrols and kills on touch and is bombed`() {
        val b = Lvl(20, 5).floor(3)
        b.put(8, 2, 'P').put(11, 2, '^').put(16, 2, 'W')
        val level = LevelData.fromAscii("hog", "hog", "hog", b.text(), bombs = 2)

        val eng = GameEngine(level)
        Script(eng).idle(700)
        assertEquals(Status.DEAD, eng.status)
        assertEquals(DeathReason.HEDGEHOG, eng.deathReason)

        val eng2 = GameEngine(level)
        val s2 = Script(eng2)
        s2.bomb() // at (8,2)
        s2.stepLeft(3) // Mario to x=5 (outside radius 2 of x=8)
        assertEquals(5, eng2.marioX)
        s2.idle(200)
        assertEquals(Status.PLAYING, eng2.status)
        assertTrue("hedgehog walking into bomb should be blown up, hogs=${eng2.hedgehogs}", eng2.hedgehogs.isEmpty())
    }

    @Test
    fun `mario walking into water pit drowns and pushing block into pit wins`() {
        // W enclosed high above so Mario never touches it except via pushing into pit.
        val b = Lvl(14, 8)
        b.floor(3)
        b.rect(8, 3, 13, 5, '.')
        b.rect(8, 6, 13, 6, '~')
        b.put(4, 2, 'P').put(6, 2, 'W')
        val winEng = GameEngine(LevelData.fromAscii("pitw", "pitw", "pitw", b.text()))
        Script(winEng).hold(FrameInput(right = true), 120)
        assertEquals(Status.WON, winEng.status)

        // Pure drown check: W enclosed on a sealed ledge out of Mario's reach.
        val b2 = Lvl(14, 8)
        b2.floor(3)
        b2.rect(9, 3, 13, 5, '.')
        b2.rect(9, 6, 13, 6, '~')
        b2.rect(0, 0, 3, 0, '#') // ceiling
        b2.rect(0, 1, 0, 1, '#')
        b2.rect(2, 1, 3, 1, '#') // sealed W at (1,1)
        b2.put(1, 1, 'W')
        b2.put(5, 2, 'P')
        val drownEng = GameEngine(LevelData.fromAscii("drown", "drown", "drown", b2.text()))
        Script(drownEng).hold(FrameInput(right = true), 160)
        assertEquals(Status.DEAD, drownEng.status)
        assertEquals(DeathReason.DROWNED, drownEng.deathReason)
    }

    @Test
    fun `hanging above top rung holds position without infinite air climb and extends upward`() {
        val b = Lvl(14, 8).floor(6).put(3, 5, 'P').put(11, 5, 'W')
        val eng = GameEngine(LevelData.fromAscii("hang", "hang", "hang", b.text(), ladders = 10))
        val s = Script(eng)
        s.stepRight(1) // x=4
        s.ladder() // rung at (4,5)
        s.climbUp(1) // hangs at (4,4)
        assertEquals(4, eng.marioY)
        s.idle(30)
        assertEquals("hanging by hands on top rung does not fall", 4, eng.marioY)
        s.climbUp(3) // cannot climb higher into thin air
        assertEquals(4, eng.marioY)
        // Extend ladder above and continue climbing.
        s.ladder() // places at (4,4) current cell
        s.climbUp(1) // hangs at (4,3)
        assertEquals(3, eng.marioY)
        s.ladder() // curIsLadder at (4,3)? placed at (4,3)? Let's check preview below
    }

    @Test
    fun `snapshot deepCopy is independent and reset restores initial state`() {
        val b = Lvl(14, 5).floor(2).put(2, 1, 'P').put(4, 1, 'W')
        b.rect(12, 1, 12, 2, '~')
        val level = LevelData.fromAscii("copy", "copy", "copy", b.text(), bombs = 1)
        val eng = GameEngine(level)
        val snap = eng.deepCopy()
        Script(eng).hold(FrameInput(right = true), 24)
        assertTrue(eng.marioX != snap.marioX)
        assertEquals(2, snap.marioX)
        eng.reset()
        assertEquals(2, eng.marioX)
        assertEquals(1, eng.bombsLeft)
        assertEquals(Status.PLAYING, eng.status)
    }
}
