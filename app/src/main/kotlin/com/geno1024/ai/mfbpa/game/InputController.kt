package com.geno1024.ai.mfbpa.game

enum class PadDir { LEFT, RIGHT, UP, DOWN }

/**
 * Combines virtual multi-touch D-pad directions, physical keyboard directions and
 * edge-triggered tool queues into deterministic [FrameInput] frames.
 *
 * Pure Kotlin (no Android imports) so unit tests can verify debouncing, queueing
 * and multi-input coexistence on the JVM. Keyboard repeat filtering lives in the
 * caller (Activity onKeyDown checks key-up edge); this class additionally caps
 * queued tool actions so a burst of taps never floods the simulation.
 */
class InputController {
    private val touchHeld = BooleanArray(PadDir.entries.size)
    private val keyHeld = BooleanArray(PadDir.entries.size)

    private var pendingBomb = 0
    private var pendingLadder = 0
    private var pendingBrick = 0

    fun setTouchDirections(dirs: Set<PadDir>) {
        for (i in touchHeld.indices) touchHeld[i] = false
        for (d in dirs) touchHeld[d.ordinal] = true
    }

    fun setKeyDirection(dir: PadDir, pressed: Boolean) {
        keyHeld[dir.ordinal] = pressed
    }

    private fun isHeld(dir: PadDir) = touchHeld[dir.ordinal] || keyHeld[dir.ordinal]

    val leftHeld: Boolean get() = isHeld(PadDir.LEFT)
    val rightHeld: Boolean get() = isHeld(PadDir.RIGHT)
    val upHeld: Boolean get() = isHeld(PadDir.UP)
    val downHeld: Boolean get() = isHeld(PadDir.DOWN)

    val queuedBombCount: Int get() = pendingBomb
    val queuedLadderCount: Int get() = pendingLadder
    val queuedBrickCount: Int get() = pendingBrick

    fun triggerBomb() {
        pendingBomb = (pendingBomb + 1).coerceAtMost(MAX_QUEUED_TOOLS)
    }

    fun triggerLadder() {
        pendingLadder = (pendingLadder + 1).coerceAtMost(MAX_QUEUED_TOOLS)
    }

    fun triggerBrick() {
        pendingBrick = (pendingBrick + 1).coerceAtMost(MAX_QUEUED_TOOLS)
    }

    /**
     * Produces one simulation frame and consumes at most one queued press per tool,
     * guaranteeing each press appears in exactly one [FrameInput] (edge trigger).
     */
    fun nextFrameInput(): FrameInput {
        val bomb = pendingBomb > 0
        val ladder = pendingLadder > 0
        val brick = pendingBrick > 0
        if (bomb) pendingBomb--
        if (ladder) pendingLadder--
        if (brick) pendingBrick--
        return FrameInput(
            left = leftHeld,
            right = rightHeld,
            up = upHeld,
            down = downHeld,
            bomb = bomb,
            ladder = ladder,
            brick = brick,
        )
    }

    /** Clears held directions (on focus loss / pause) while keeping queued presses. */
    fun clearHeld() {
        touchHeld.fill(false)
        keyHeld.fill(false)
    }

    fun clearAll() {
        clearHeld()
        pendingBomb = 0
        pendingLadder = 0
        pendingBrick = 0
    }

    companion object {
        const val MAX_QUEUED_TOOLS = 3
    }
}
