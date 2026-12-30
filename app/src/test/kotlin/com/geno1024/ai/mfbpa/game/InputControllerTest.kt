package com.geno1024.ai.mfbpa.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputControllerTest {
    @Test
    fun `tool presses are edge triggered one per frame`() {
        val c = InputController()
        c.triggerBomb()
        c.triggerLadder()
        c.triggerBrick()
        val f1 = c.nextFrameInput()
        assertTrue(f1.bomb)
        assertTrue(f1.ladder)
        assertTrue(f1.brick)
        val f2 = c.nextFrameInput()
        assertFalse(f2.bomb)
        assertFalse(f2.ladder)
        assertFalse(f2.brick)
    }

    @Test
    fun `rapid taps queue up to cap and drain one per tick`() {
        val c = InputController()
        repeat(10) { c.triggerBomb() }
        assertEquals(InputController.MAX_QUEUED_TOOLS, c.queuedBombCount)
        var count = 0
        repeat(10) {
            if (c.nextFrameInput().bomb) count++
        }
        assertEquals(InputController.MAX_QUEUED_TOOLS, count)
    }

    @Test
    fun `touch and keyboard directions combine and clearHeld releases both`() {
        val c = InputController()
        c.setTouchDirections(setOf(PadDir.LEFT, PadDir.UP))
        c.setKeyDirection(PadDir.RIGHT, true)
        assertTrue(c.leftHeld)
        assertTrue(c.upHeld)
        assertTrue(c.rightHeld)
        assertFalse(c.downHeld)

        c.setTouchDirections(emptySet())
        assertFalse("touch released but key still holds RIGHT", c.leftHeld)
        assertTrue(c.rightHeld)

        c.setTouchDirections(setOf(PadDir.DOWN))
        c.clearHeld()
        assertFalse(c.downHeld)
        assertFalse(c.rightHeld)
        assertFalse(c.leftHeld)
    }

    @Test
    fun `down direction rides along with tool input for down-brick and down-ladder`() {
        val c = InputController()
        c.setTouchDirections(setOf(PadDir.DOWN))
        c.triggerBrick()
        c.triggerLadder()
        val f = c.nextFrameInput()
        assertTrue(f.down)
        assertTrue(f.brick)
        assertTrue(f.ladder)
        assertFalse(f.bomb)
    }

    @Test
    fun `clearAll drops queued presses too`() {
        val c = InputController()
        c.triggerBomb()
        c.triggerBrick()
        c.setKeyDirection(PadDir.LEFT, true)
        c.clearAll()
        val f = c.nextFrameInput()
        assertFalse(f.bomb)
        assertFalse(f.brick)
        assertFalse(f.left)
        assertEquals(0, c.queuedBombCount)
    }
}
