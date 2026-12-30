package com.geno1024.ai.mfbpa.game

data class Cell(val x: Int, val y: Int)

data class FrameInput(
    val left: Boolean = false,
    val right: Boolean = false,
    val up: Boolean = false,
    val down: Boolean = false,
    val bomb: Boolean = false,
    val ladder: Boolean = false,
    val brick: Boolean = false,
)

enum class Status { PLAYING, WON, DEAD, WARPED }

enum class DeathReason {
    NONE,
    CRUSHED,
    DROWNED,
    LAVA,
    EXPLOSION,
    CANNONBALL,
    FIREBALL,
    MAGIC_BOLT,
    HEDGEHOG,
    BOSS,
    TIME_UP,
    BOMBED_FORBIDDEN_BLOCK,
}

const val PROJ_CANNON = 1
const val PROJ_FIRE = 2
const val PROJ_MAGIC = 3

data class PlacedBomb(var x: Int, var y: Int, var fuse: Int)
data class Projectile(val x: Int, val y: Int, val dx: Int, val dy: Int, val kind: Int)
data class Hedgehog(var x: Int, var y: Int, var dir: Int)
data class ActiveExplosion(val cells: List<Cell>, val startTick: Int)
data class ActiveSplash(val x: Int, val y: Int, val lava: Boolean, val startTick: Int)
data class ActiveSparkle(val x: Int, val y: Int, val startTick: Int)

sealed interface GameEvent {
    data object Step : GameEvent
    data object Climb : GameEvent
    data class Push(val x: Int, val y: Int) : GameEvent
    data class Thud(val x: Int, val y: Int) : GameEvent
    data class BombPlaced(val x: Int, val y: Int) : GameEvent
    data class LadderPlaced(val x: Int, val y: Int) : GameEvent
    data class BlockPlaced(val x: Int, val y: Int) : GameEvent
    data class Explosion(val cells: List<Cell>, val originX: Int, val originY: Int) : GameEvent
    data class Splash(val x: Int, val y: Int, val lava: Boolean) : GameEvent
    data class Coin(val x: Int, val y: Int, val total: Int) : GameEvent
    data class Pickup(val x: Int, val y: Int, val kind: Int) : GameEvent
    data class ItemSpawned(val x: Int, val y: Int, val kind: Int) : GameEvent
    data class CannonFired(val x: Int, val y: Int) : GameEvent
    data class SwitchToggled(val open: Boolean) : GameEvent
    data class SwitchFrozen(val open: Boolean) : GameEvent
    data class HedgehogKilled(val x: Int, val y: Int) : GameEvent
    data class BossDamaged(val hpLeft: Int, val x: Int, val y: Int) : GameEvent
    data class Dispelled(val cells: List<Cell>) : GameEvent
    data object Buzz : GameEvent
    data class Death(val reason: DeathReason) : GameEvent
    data class Win(
        val ticks: Int,
        val coins: Int,
        val coinsTotal: Int,
        val bombsLeft: Int,
        val laddersLeft: Int,
        val bricksLeft: Int,
        val bossDefeated: Boolean,
    ) : GameEvent
    data class Warp(val targetId: String) : GameEvent
}

/**
 * Deterministic fixed-step (60 Hz) grid simulation of Mario Forever: Block Party.
 * Pure Kotlin (no Android imports), fully unit-testable and scriptable.
 */
class GameEngine(val level: LevelData) {
    val width: Int = level.gridWidth
    val height: Int = level.gridHeight
    private val normRows: List<String> = level.normalizedRows()

    val terrain = IntArray(width * height)
    val blocks = IntArray(width * height)
    val items = IntArray(width * height)
    val placedBrick = BooleanArray(width * height)
    val airborne = BooleanArray(width * height)
    val fallDist = IntArray(width * height)

    // Visual interpolation hints for blocks moved by push or gravity.
    val animFromX = IntArray(width * height)
    val animFromY = IntArray(width * height)
    val animStartTick = IntArray(width * height)
    val animDuration = IntArray(width * height)

    val marioStartX: Int
    val marioStartY: Int
    val coinsTotal: Int
    val targetTotal: Int
    private val initialHedgehogs: List<Hedgehog>

    var marioX = 0
        private set
    var marioY = 0
        private set
    var marioFromX = 0
        private set
    var marioFromY = 0
        private set
    var marioAnimTick = 0
        private set
    var marioAnimDuration = GameTuning.PLAYER_STEP_TICKS
        private set
    var facing = 1
        private set
    var onLadder = false
        private set

    var bombsLeft = level.bombs
        private set
    var laddersLeft = level.ladders
        private set
    var bricksLeft = level.bricks
        private set
    var coinsCollected = 0
        private set

    var gatesOpen = level.gatesOpen
        private set
    var tickCount = 0
        private set

    var status = Status.PLAYING
        private set
    var deathReason = DeathReason.NONE
        private set
    var statusTick = 0
        private set
    var warpTargetId: String? = null
        private set

    var bossHp = level.boss?.hp ?: 0
        private set
    var bossStunTicks = 0
        private set
    var bossInvulnTicks = 0
        private set
    private var bossTimer = 0
    private var bossBurstRemaining = 0
    private var bossBurstCooldown = 0
    private var bossDropTimer = 0
    private var bossDropIndex = 0
    private var bossAssistTimer = 0
    val bossDefeated: Boolean get() = level.boss != null && bossHp <= 0

    val bombs = mutableListOf<PlacedBomb>()
    val projectiles = mutableListOf<Projectile>()
    val hedgehogs = mutableListOf<Hedgehog>()
    val activeExplosions = mutableListOf<ActiveExplosion>()
    val activeSplashes = mutableListOf<ActiveSplash>()
    val activeSparkles = mutableListOf<ActiveSparkle>()

    private var moveCooldown = 0
    private var fallCooldown = 0
    private var warpCooldown = 0

    private val events = ArrayList<GameEvent>()

    init {
        var foundX = -1
        var foundY = -1
        var woodCount = 0
        var coinCount = 0
        val hogs = ArrayList<Hedgehog>()
        for (y in 0 until height) {
            val row = normRows[y]
            for (x in 0 until width) {
                val ch = row[x]
                val i = idx(x, y)
                when (ch) {
                    '#' -> terrain[i] = Tile.SOLID
                    '=' -> terrain[i] = Tile.STEEL
                    '~' -> terrain[i] = Tile.WATER
                    '!' -> terrain[i] = Tile.LAVA
                    'H' -> terrain[i] = Tile.LADDER
                    's' -> terrain[i] = Tile.SWITCH
                    'G' -> terrain[i] = Tile.GATE
                    '<' -> terrain[i] = Tile.CANNON_L
                    '>' -> terrain[i] = Tile.CANNON_R
                    'O' -> terrain[i] = Tile.RING
                    'W' -> {
                        blocks[i] = BlockKind.WOOD
                        woodCount++
                    }
                    'B' -> blocks[i] = BlockKind.CRATE
                    'I' -> blocks[i] = BlockKind.IRON
                    'C' -> blocks[i] = BlockKind.ICE
                    '*' -> {
                        items[i] = ItemKind.COIN
                        coinCount++
                    }
                    '+' -> items[i] = ItemKind.BOMB
                    'L' -> items[i] = ItemKind.LADDER
                    'k' -> items[i] = ItemKind.BRICK
                    '^' -> hogs += Hedgehog(x, y, dir = if (x % 2 == 0) 1 else -1)
                    'P' -> {
                        foundX = x
                        foundY = y
                    }
                    else -> Unit
                }
                animFromX[i] = x
                animFromY[i] = y
                animDuration[i] = GameTuning.BLOCK_FALL_TICKS
            }
        }
        if (foundX < 0) {
            foundX = 1
            foundY = 1
        }
        marioStartX = foundX
        marioStartY = foundY
        marioX = foundX
        marioY = foundY
        marioFromX = foundX
        marioFromY = foundY
        coinsTotal = coinCount
        targetTotal = woodCount
        hedgehogs += hogs
        initialHedgehogs = hogs.map { it.copy() }
    }

    private constructor(other: GameEngine) : this(other.level) {
        copyStateFrom(other)
    }

    fun deepCopy(): GameEngine = GameEngine(this)

    fun reset() {
        copyStateFrom(GameEngine(level))
        events.clear()
    }

    private fun copyStateFrom(other: GameEngine) {
        System.arraycopy(other.terrain, 0, terrain, 0, terrain.size)
        System.arraycopy(other.blocks, 0, blocks, 0, blocks.size)
        System.arraycopy(other.items, 0, items, 0, items.size)
        System.arraycopy(other.placedBrick, 0, placedBrick, 0, placedBrick.size)
        System.arraycopy(other.airborne, 0, airborne, 0, airborne.size)
        System.arraycopy(other.fallDist, 0, fallDist, 0, fallDist.size)
        System.arraycopy(other.animFromX, 0, animFromX, 0, animFromX.size)
        System.arraycopy(other.animFromY, 0, animFromY, 0, animFromY.size)
        System.arraycopy(other.animStartTick, 0, animStartTick, 0, animStartTick.size)
        System.arraycopy(other.animDuration, 0, animDuration, 0, animDuration.size)

        marioX = other.marioX
        marioY = other.marioY
        marioFromX = other.marioFromX
        marioFromY = other.marioFromY
        marioAnimTick = other.marioAnimTick
        marioAnimDuration = other.marioAnimDuration
        facing = other.facing
        onLadder = other.onLadder

        bombsLeft = other.bombsLeft
        laddersLeft = other.laddersLeft
        bricksLeft = other.bricksLeft
        coinsCollected = other.coinsCollected
        gatesOpen = other.gatesOpen
        tickCount = other.tickCount
        status = other.status
        deathReason = other.deathReason
        statusTick = other.statusTick
        warpTargetId = other.warpTargetId

        bossHp = other.bossHp
        bossStunTicks = other.bossStunTicks
        bossInvulnTicks = other.bossInvulnTicks
        bossTimer = other.bossTimer
        bossBurstRemaining = other.bossBurstRemaining
        bossBurstCooldown = other.bossBurstCooldown
        bossDropTimer = other.bossDropTimer
        bossDropIndex = other.bossDropIndex
        bossAssistTimer = other.bossAssistTimer

        bombs.clear()
        bombs += other.bombs.map { it.copy() }
        projectiles.clear()
        projectiles += other.projectiles.map { it.copy() }
        hedgehogs.clear()
        hedgehogs += other.hedgehogs.map { it.copy() }
        activeExplosions.clear()
        activeExplosions += other.activeExplosions.map { it.copy() }
        activeSplashes.clear()
        activeSplashes += other.activeSplashes.map { it.copy() }
        activeSparkles.clear()
        activeSparkles += other.activeSparkles.map { it.copy() }

        moveCooldown = other.moveCooldown
        fallCooldown = other.fallCooldown
        warpCooldown = other.warpCooldown
        events.clear()
    }

    val remainingTargets: Int get() = blocks.count { it == BlockKind.WOOD }

    val remainingTimeSec: Int
        get() = if (level.timeLimitSec <= 0) 0
        else ((level.timeLimitSec * GameTuning.FPS - tickCount).coerceAtLeast(0) + GameTuning.FPS - 1) / GameTuning.FPS

    fun drainEvents(): List<GameEvent> {
        if (events.isEmpty()) return emptyList()
        val out = ArrayList(events)
        events.clear()
        return out
    }

    private fun emit(e: GameEvent) {
        events += e
    }

    private fun idx(x: Int, y: Int) = y * width + x
    private fun inBounds(x: Int, y: Int) = x in 0 until width && y in 0 until height
    private fun isHardTerrain(t: Int): Boolean =
        t == Tile.SOLID || t == Tile.STEEL || t == Tile.CANNON_L || t == Tile.CANNON_R

    private fun isSupportTerrain(t: Int): Boolean =
        isHardTerrain(t) || (t == Tile.GATE && !gatesOpen)

    fun isTerrainOpenForMario(x: Int, y: Int): Boolean {
        if (!inBounds(x, y)) return false
        val t = terrain[idx(x, y)]
        if (isHardTerrain(t)) return false
        if (t == Tile.GATE && !gatesOpen && !(x == marioX && y == marioY)) return false
        return true
    }

    fun canMarioEnter(x: Int, y: Int): Boolean =
        isTerrainOpenForMario(x, y) && blocks[idx(x, y)] == BlockKind.NONE

    private fun isLiquidTerrain(t: Int) = t == Tile.WATER || t == Tile.LAVA

    private fun canPlaceLadderTerrainAt(x: Int, y: Int): Boolean {
        if (!inBounds(x, y)) return false
        if (terrain[idx(x, y)] != Tile.EMPTY) return false
        if (blocks[idx(x, y)] != BlockKind.NONE) return false
        if (bombs.any { it.x == x && it.y == y }) return false
        return true
    }

    private fun canBlockOccupy(x: Int, y: Int): Boolean {
        if (!inBounds(x, y)) return false
        val t = terrain[idx(x, y)]
        if (t != Tile.EMPTY) return false
        if (blocks[idx(x, y)] != BlockKind.NONE) return false
        if (marioX == x && marioY == y) return false
        if (bombs.any { it.x == x && it.y == y }) return false
        return true
    }

    private fun isMarioGrounded(): Boolean {
        if (marioY + 1 >= height) return false
        val b = idx(marioX, marioY + 1)
        return isSupportTerrain(terrain[b]) || blocks[b] != BlockKind.NONE
    }

    fun ladderPreviewCell(downHeld: Boolean): Cell? {
        if (laddersLeft <= 0) return null
        val curIsLadder = inBounds(marioX, marioY) && terrain[idx(marioX, marioY)] == Tile.LADDER
        val candidates = buildList {
            when {
                downHeld -> {
                    add(marioX to (marioY + 1))
                    add(marioX to marioY)
                }
                curIsLadder -> {
                    add(marioX to (marioY - 1))
                    add(marioX to marioY)
                }
                else -> {
                    add(marioX to marioY)
                    add(marioX to (marioY + 1))
                    add((marioX + facing) to marioY)
                }
            }
        }.distinct()
        for ((x, y) in candidates) {
            if (canPlaceLadderTerrainAt(x, y)) return Cell(x, y)
        }
        return null
    }

    data class BrickPreview(val cell: Cell, val willStepUp: Boolean)

    fun brickPreview(downHeld: Boolean): BrickPreview? {
        if (bricksLeft <= 0) return null
        val candidates: List<Triple<Int, Int, Boolean>> = if (downHeld) {
            // Down held: fill floor pit at foot-floor row ahead, or directly below feet. Never lift Mario.
            listOf(
                Triple(marioX + facing, marioY + 1, false),
                Triple(marioX, marioY + 1, false),
            )
        } else {
            // Neutral: place stepping brick at body height in front and climb on top;
            // under low ceilings fall back to filling the floor pit ahead.
            listOf(
                Triple(marioX + facing, marioY, canStepUpAfterBrick(marioX + facing, marioY)),
                Triple(marioX + facing, marioY + 1, false),
                Triple(marioX, marioY + 1, false),
            )
        }
        for ((x, y, stepUp) in candidates) {
            if (canBlockOccupy(x, y)) return BrickPreview(Cell(x, y), stepUp)
        }
        return null
    }

    private fun canStepUpAfterBrick(bx: Int, by: Int): Boolean {
        if (by != marioY) return false
        if (!isMarioGrounded() && !onLadder) return false
        if (!canMarioEnter(marioX, marioY - 1)) return false
        if (isLiquidTerrain(terrain[idx(marioX, marioY - 1)])) return false
        if (!canMarioEnter(bx, by - 1)) return false
        if (isLiquidTerrain(terrain[idx(bx, by - 1)])) return false
        return true
    }

    fun signAt(x: Int, y: Int): SignData? = level.signs.firstOrNull { it.x == x && it.y == y }

    /** Currently readable sign near Mario (within 1 tile), shown on HUD. */
    fun activeSign(): SignData? {
        for (s in level.signs) {
            if (Math.abs(s.x - marioX) <= 1 && Math.abs(s.y - marioY) <= 1) return s
        }
        return null
    }

    fun bossFootprint(): List<Cell> {
        val b = level.boss ?: return emptyList()
        val out = ArrayList<Cell>(4)
        for (dy in 0..1) for (dx in 0..1) out += Cell(b.x + dx, b.y + dy)
        return out
    }

    private fun moveMarioTo(nx: Int, ny: Int, duration: Int) {
        marioFromX = marioX
        marioFromY = marioY
        marioX = nx
        marioY = ny
        marioAnimTick = tickCount
        marioAnimDuration = duration
    }

    private fun canPushBlockInto(x: Int, y: Int): Boolean {
        if (!inBounds(x, y)) return false
        val t = terrain[idx(x, y)]
        if (isHardTerrain(t)) return false
        if (t == Tile.GATE && !gatesOpen) return false
        if (t == Tile.LADDER || t == Tile.RING || t == Tile.SWITCH) return false
        if (blocks[idx(x, y)] != BlockKind.NONE) return false
        if (bombs.any { it.x == x && it.y == y }) return false
        return true
    }

    private fun tryHorizontalMove(dir: Int) {
        facing = dir
        val nx = marioX + dir
        val ny = marioY
        if (canMarioEnter(nx, ny)) {
            moveMarioTo(nx, ny, GameTuning.PLAYER_STEP_TICKS)
            onLadder = inBounds(nx, ny) && terrain[idx(nx, ny)] == Tile.LADDER
            moveCooldown = GameTuning.PLAYER_STEP_TICKS
            emit(GameEvent.Step)
            checkMarioLiquid()
            checkHedgehogContact()
            checkProjectileContact()
            if (status == Status.PLAYING) checkPickupsAndRing()
            return
        }
        if (inBounds(nx, ny)) {
            val i = idx(nx, ny)
            val b = blocks[i]
            val pushable = b == BlockKind.WOOD || b == BlockKind.ICE ||
                (b == BlockKind.CRATE && !placedBrick[i])
            if (pushable && !airborne[i] && canPushBlockInto(nx + dir, ny)) {
                val destX = nx + dir
                val di = idx(destX, ny)
                val destT = terrain[di]
                blocks[i] = BlockKind.NONE
                airborne[i] = false
                fallDist[i] = 0
                placedBrick[i] = false
                if (destT == Tile.WATER || destT == Tile.LAVA) {
                    activeSplashes += ActiveSplash(destX, ny, destT == Tile.LAVA, tickCount)
                    emit(GameEvent.Splash(destX, ny, lava = destT == Tile.LAVA))
                } else {
                    blocks[di] = b
                    placedBrick[di] = false
                    animFromX[di] = nx
                    animFromY[di] = ny
                    animStartTick[di] = tickCount
                    animDuration[di] = GameTuning.PLAYER_STEP_TICKS
                    airborne[di] = false
                    fallDist[di] = 0
                    squashHedgehogsAt(destX, ny)
                }
                moveMarioTo(nx, ny, GameTuning.PLAYER_STEP_TICKS)
                onLadder = terrain[idx(nx, ny)] == Tile.LADDER
                moveCooldown = GameTuning.PLAYER_STEP_TICKS
                emit(GameEvent.Push(nx, ny))
                checkHedgehogContact()
                checkProjectileContact()
                if (status == Status.PLAYING) checkPickupsAndRing()
                return
            }
        }
        moveCooldown = GameTuning.PLAYER_STEP_TICKS / 2
    }

    private fun squashHedgehogsAt(x: Int, y: Int) {
        val it = hedgehogs.iterator()
        while (it.hasNext()) {
            val h = it.next()
            if (h.x == x && h.y == y) {
                it.remove()
                emit(GameEvent.HedgehogKilled(x, y))
            }
        }
    }

    private fun tryPlantBomb() {
        if (bombsLeft <= 0 || bombs.any { it.x == marioX && it.y == marioY }) {
            emit(GameEvent.Buzz)
            return
        }
        bombsLeft--
        bombs += PlacedBomb(marioX, marioY, GameTuning.BOMB_FUSE_TICKS)
        emit(GameEvent.BombPlaced(marioX, marioY))
    }

    private fun tryPlaceLadder(downHeld: Boolean) {
        if (laddersLeft <= 0) {
            emit(GameEvent.Buzz)
            return
        }
        val cell = ladderPreviewCell(downHeld)
        if (cell == null) {
            emit(GameEvent.Buzz)
            return
        }
        terrain[idx(cell.x, cell.y)] = Tile.LADDER
        laddersLeft--
        emit(GameEvent.LadderPlaced(cell.x, cell.y))
        if (cell.x == marioX && cell.y == marioY) {
            onLadder = true
            moveCooldown = maxOf(moveCooldown, GameTuning.PLAYER_STEP_TICKS / 2)
        }
    }

    private fun tryPlaceBrick(downHeld: Boolean) {
        if (bricksLeft <= 0) {
            emit(GameEvent.Buzz)
            return
        }
        val preview = brickPreview(downHeld)
        if (preview == null) {
            emit(GameEvent.Buzz)
            return
        }
        val x = preview.cell.x
        val y = preview.cell.y
        val i = idx(x, y)
        blocks[i] = BlockKind.CRATE
        placedBrick[i] = true
        airborne[i] = false
        fallDist[i] = 0
        animFromX[i] = x
        animFromY[i] = y
        animStartTick[i] = tickCount
        animDuration[i] = GameTuning.PLAYER_STEP_TICKS
        bricksLeft--
        emit(GameEvent.BlockPlaced(x, y))
        if (preview.willStepUp && canMarioEnter(x, y - 1)) {
            moveMarioTo(x, y - 1, GameTuning.PLAYER_STEP_TICKS)
            onLadder = terrain[idx(x, y - 1)] == Tile.LADDER
            moveCooldown = GameTuning.PLAYER_STEP_TICKS
            checkHedgehogContact()
            checkProjectileContact()
            if (status == Status.PLAYING) checkPickupsAndRing()
        }
    }

    /**
     * Advance one 1/60s simulation tick. `bomb`, `ladder` and `brick` are edge-triggered
     * actions: pass `true` for a single tick per press (caller debounces held buttons).
     */
    fun tick(input: FrameInput = FrameInput()) {
        if (status != Status.PLAYING) return
        tickCount++
        if (moveCooldown > 0) moveCooldown--
        if (fallCooldown > 0) fallCooldown--
        if (warpCooldown > 0) warpCooldown--

        if (input.bomb) tryPlantBomb()
        if (status == Status.PLAYING && input.ladder) tryPlaceLadder(input.down)
        if (status == Status.PLAYING && input.brick) tryPlaceBrick(input.down)
        if (status != Status.PLAYING) return

        val curIsLadder = terrain[idx(marioX, marioY)] == Tile.LADDER
        var climbed = false
        val aboveIsLadder = inBounds(marioX, marioY - 1) && terrain[idx(marioX, marioY - 1)] == Tile.LADDER
        val belowIsLadder = inBounds(marioX, marioY + 1) && terrain[idx(marioX, marioY + 1)] == Tile.LADDER
        if (input.up && !input.down && moveCooldown <= 0) {
            // From a ladder rung Mario can climb onto the rung overhead or hang one cell
            // above the top rung (still holding on via onLadder). While hanging above the
            // top rung (curIsLadder == false) he cannot pull himself higher into empty air:
            // he must extend the ladder with Ladder or step sideways onto a ledge.
            if ((curIsLadder || aboveIsLadder) &&
                canMarioEnter(marioX, marioY - 1) &&
                !isLiquidTerrain(terrain[idx(marioX, marioY - 1)])
            ) {
                moveMarioTo(marioX, marioY - 1, GameTuning.PLAYER_CLIMB_TICKS)
                onLadder = true
                moveCooldown = GameTuning.PLAYER_CLIMB_TICKS
                climbed = true
                emit(GameEvent.Climb)
                checkHedgehogContact()
                checkProjectileContact()
                if (status == Status.PLAYING) checkPickupsAndRing()
            }
        } else if (input.down && !input.up && moveCooldown <= 0 && (curIsLadder || belowIsLadder)) {
            if (inBounds(marioX, marioY + 1) && canMarioEnter(marioX, marioY + 1) &&
                !isLiquidTerrain(terrain[idx(marioX, marioY + 1)])
            ) {
                moveMarioTo(marioX, marioY + 1, GameTuning.PLAYER_CLIMB_TICKS)
                onLadder = terrain[idx(marioX, marioY)] == Tile.LADDER
                moveCooldown = GameTuning.PLAYER_CLIMB_TICKS
                climbed = true
                emit(GameEvent.Climb)
                checkMarioLiquid()
                checkHedgehogContact()
                checkProjectileContact()
                if (status == Status.PLAYING) checkPickupsAndRing()
            } else {
                moveCooldown = 3
            }
        }

        if (!climbed && status == Status.PLAYING && moveCooldown <= 0) {
            if (input.left && !input.right) tryHorizontalMove(-1)
            else if (input.right && !input.left) tryHorizontalMove(1)
        }

        if (status != Status.PLAYING) return
        blockGravityStep()
        if (status == Status.PLAYING) marioGravityStep()
        if (status == Status.PLAYING) updateBombs()
        if (status == Status.PLAYING) updateCannonsAndProjectiles()
        if (status == Status.PLAYING) updateBoss()
        if (status == Status.PLAYING) updateHedgehogs()
        if (status == Status.PLAYING) {
            checkMarioLiquid()
            checkHedgehogContact()
            checkProjectileContact()
        }
        if (status == Status.PLAYING) checkPickupsAndRing()
        if (status == Status.PLAYING) checkWinAndTimer()
    }

    fun resumeAfterWarpDialog() {
        if (status == Status.WARPED && warpTargetId != null && level.id != warpTargetId) {
            status = Status.PLAYING
            warpTargetId = null
            warpCooldown = GameTuning.WARP_COOLDOWN_TICKS
        }
    }

    private fun blockGravityStep() {
        if (tickCount % GameTuning.BLOCK_FALL_TICKS != 0) return
        for (y in height - 1 downTo 0) {
            for (x in 0 until width) {
                val i = idx(x, y)
                val b = blocks[i]
                if (b == BlockKind.NONE) continue
                if (placedBrick[i]) continue // player-placed bricks stay where built

                if (y + 1 >= height) {
                    blocks[i] = BlockKind.NONE
                    emit(GameEvent.Splash(x, height - 1, lava = level.theme == Theme.LAVA || level.theme == Theme.CASTLE))
                    continue
                }

                val bi = idx(x, y + 1)
                val belowT = terrain[bi]

                if (belowT == Tile.WATER || belowT == Tile.LAVA) {
                    blocks[i] = BlockKind.NONE
                    airborne[i] = false
                    fallDist[i] = 0
                    activeSplashes += ActiveSplash(x, y + 1, belowT == Tile.LAVA, tickCount)
                    emit(GameEvent.Splash(x, y + 1, lava = belowT == Tile.LAVA))
                    continue
                }

                if (isSupportTerrain(belowT) || blocks[bi] != BlockKind.NONE) {
                    if (airborne[i] && fallDist[i] > 0) {
                        activeSparkles += ActiveSparkle(x, y, tickCount)
                        emit(GameEvent.Thud(x, y))
                    }
                    airborne[i] = false
                    fallDist[i] = 0
                    continue
                }

                if (marioX == x && marioY == y + 1) {
                    if (!airborne[i] || fallDist[i] < GameTuning.CRUSH_MIN_FALL_DIST) {
                        // Resting on his head (push-out wedge) or gentle <=1-gap drop: he holds it up.
                        airborne[i] = false
                        fallDist[i] = 0
                        continue
                    }
                    // Heavy drop from >= 2 empty cells: crushes Mario.
                    blocks[bi] = b
                    blocks[i] = BlockKind.NONE
                    airborne[bi] = true
                    fallDist[bi] = fallDist[i] + 1
                    placedBrick[bi] = false
                    animFromX[bi] = x
                    animFromY[bi] = y
                    animStartTick[bi] = tickCount
                    animDuration[bi] = GameTuning.BLOCK_FALL_TICKS
                    airborne[i] = false
                    fallDist[i] = 0
                    emit(GameEvent.Thud(x, y + 1))
                    killMario(DeathReason.CRUSHED)
                    return
                }

                // Free fall by one cell.
                val newDist = fallDist[i] + 1
                blocks[bi] = b
                blocks[i] = BlockKind.NONE
                placedBrick[bi] = false
                placedBrick[i] = false
                animFromX[bi] = x
                animFromY[bi] = y
                animStartTick[bi] = tickCount
                animDuration[bi] = GameTuning.BLOCK_FALL_TICKS
                airborne[bi] = true
                fallDist[bi] = newDist
                airborne[i] = false
                fallDist[i] = 0
                squashHedgehogsAt(x, y + 1)

                // Immediate landing / sinking check below the new cell.
                if (y + 2 >= height) {
                    blocks[bi] = BlockKind.NONE
                    airborne[bi] = false
                    fallDist[bi] = 0
                    emit(GameEvent.Splash(x, height - 1, lava = false))
                } else {
                    val t2 = terrain[idx(x, y + 2)]
                    if (t2 == Tile.WATER || t2 == Tile.LAVA) {
                        blocks[bi] = BlockKind.NONE
                        airborne[bi] = false
                        fallDist[bi] = 0
                        activeSplashes += ActiveSplash(x, y + 2, t2 == Tile.LAVA, tickCount)
                        emit(GameEvent.Splash(x, y + 2, lava = t2 == Tile.LAVA))
                    } else if (isSupportTerrain(t2) || blocks[idx(x, y + 2)] != BlockKind.NONE) {
                        airborne[bi] = false
                        fallDist[bi] = 0
                        emit(GameEvent.Thud(x, y + 1))
                    }
                }
            }
        }

        // Bombs also fall under gravity and fizzle out in water/lava.
        if (bombs.isNotEmpty()) {
            val it = bombs.iterator()
            while (it.hasNext()) {
                val bomb = it.next()
                if (bomb.y + 1 >= height) {
                    it.remove()
                    emit(GameEvent.Splash(bomb.x, height - 1, lava = false))
                    continue
                }
                val bi = idx(bomb.x, bomb.y + 1)
                val bt = terrain[bi]
                if (bt == Tile.WATER || bt == Tile.LAVA) {
                    it.remove()
                    activeSplashes += ActiveSplash(bomb.x, bomb.y + 1, bt == Tile.LAVA, tickCount)
                    emit(GameEvent.Splash(bomb.x, bomb.y + 1, lava = bt == Tile.LAVA))
                    continue
                }
                if (!isSupportTerrain(bt) && blocks[bi] == BlockKind.NONE && terrain[bi] != Tile.LADDER) {
                    bomb.y += 1
                }
            }
        }
    }

    private fun marioGravityStep() {
        if (onLadder) return
        if (terrain[idx(marioX, marioY)] == Tile.LADDER) return
        if (fallCooldown > 0) return
        if (marioY + 1 >= height) {
            killMario(if (level.theme == Theme.LAVA || level.theme == Theme.CASTLE) DeathReason.LAVA else DeathReason.DROWNED)
            return
        }
        val belowI = idx(marioX, marioY + 1)
        if (isSupportTerrain(terrain[belowI]) || blocks[belowI] != BlockKind.NONE) return
        if (canMarioEnter(marioX, marioY + 1)) {
            moveMarioTo(marioX, marioY + 1, GameTuning.PLAYER_FALL_TICKS)
            onLadder = terrain[idx(marioX, marioY)] == Tile.LADDER
            fallCooldown = GameTuning.PLAYER_FALL_TICKS
            checkMarioLiquid()
            if (status == Status.PLAYING) {
                checkHedgehogContact()
                checkProjectileContact()
                checkPickupsAndRing()
            }
        }
    }

    private fun checkMarioLiquid() {
        if (status != Status.PLAYING) return
        if (!inBounds(marioX, marioY)) return
        val t = terrain[idx(marioX, marioY)]
        if (t == Tile.WATER) {
            activeSplashes += ActiveSplash(marioX, marioY, false, tickCount)
            emit(GameEvent.Splash(marioX, marioY, lava = false))
            killMario(DeathReason.DROWNED)
        } else if (t == Tile.LAVA) {
            activeSplashes += ActiveSplash(marioX, marioY, true, tickCount)
            emit(GameEvent.Splash(marioX, marioY, lava = true))
            killMario(DeathReason.LAVA)
        }
    }

    private fun killMario(reason: DeathReason) {
        if (status != Status.PLAYING) return
        status = Status.DEAD
        deathReason = reason
        statusTick = tickCount
        emit(GameEvent.Death(reason))
    }

    /** Plus-shaped blast: solid/steel/cannon/closed-gate stop blast before entering cell;
     * iron blocks stop blast and survive; destructible blocks are destroyed and stop that ray. */
    fun computeBlastCells(bx: Int, by: Int): List<Cell> {
        val out = LinkedHashSet<Cell>()
        out += Cell(bx, by)
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for ((dx, dy) in dirs) {
            for (r in 1..GameTuning.BOMB_BLAST_RADIUS) {
                val x = bx + dx * r
                val y = by + dy * r
                if (!inBounds(x, y)) break
                val i = idx(x, y)
                val t = terrain[i]
                if (isHardTerrain(t)) break
                if (t == Tile.GATE && !gatesOpen) break
                if (blocks[i] == BlockKind.IRON) break
                out += Cell(x, y)
                if (blocks[i] != BlockKind.NONE) break
            }
        }
        return out.toList()
    }

    private fun updateBombs() {
        activeExplosions.removeAll { tickCount - it.startTick > 26 }
        activeSplashes.removeAll { tickCount - it.startTick > 32 }
        activeSparkles.removeAll { tickCount - it.startTick > 24 }

        if (bombs.isEmpty()) return
        for (b in bombs) b.fuse--
        val exploding = bombs.filter { it.fuse <= 0 }.sortedWith(compareBy({ it.y }, { it.x }))
        if (exploding.isEmpty()) return

        val allBlast = LinkedHashSet<Cell>()
        val destroyBlocks = LinkedHashSet<Int>()
        val breakSwitches = LinkedHashSet<Int>()
        val clearLadders = LinkedHashSet<Int>()
        val chains = HashSet<PlacedBomb>()
        var marioInBlast = false
        var forbidden = false

        for (b in exploding) {
            bombs.remove(b)
            val cells = computeBlastCells(b.x, b.y)
            allBlast += cells
            activeExplosions += ActiveExplosion(cells, tickCount)
            emit(GameEvent.Explosion(cells, b.x, b.y))
            for (c in cells) {
                val i = idx(c.x, c.y)
                if (c.x == marioX && c.y == marioY) marioInBlast = true
                when (terrain[i]) {
                    Tile.SWITCH -> breakSwitches += i
                    Tile.LADDER -> clearLadders += i
                    else -> Unit
                }
                val bk = blocks[i]
                if (bk != BlockKind.NONE && bk != BlockKind.IRON) {
                    if (bk == BlockKind.WOOD && level.noBombTargets) {
                        forbidden = true
                    } else {
                        destroyBlocks += i
                    }
                }
            }
        }

        for (other in bombs) {
            if (Cell(other.x, other.y) in allBlast) {
                other.fuse = minOf(other.fuse, GameTuning.CHAIN_FUSE_TICKS)
            }
        }

        for (i in clearLadders) terrain[i] = Tile.EMPTY
        for (i in destroyBlocks) {
            blocks[i] = BlockKind.NONE
            placedBrick[i] = false
            airborne[i] = false
            fallDist[i] = 0
        }
        if (breakSwitches.isNotEmpty()) {
            for (i in breakSwitches) terrain[i] = Tile.SWITCH_BROKEN
            gatesOpen = !gatesOpen
            emit(GameEvent.SwitchFrozen(gatesOpen))
        }

        val hogIt = hedgehogs.iterator()
        while (hogIt.hasNext()) {
            val h = hogIt.next()
            if (Cell(h.x, h.y) in allBlast) {
                hogIt.remove()
                emit(GameEvent.HedgehogKilled(h.x, h.y))
            }
        }

        if (level.boss != null && bossHp > 0 && bossInvulnTicks <= 0) {
            val hit = bossFootprint().any { it in allBlast }
            if (hit) damageBoss(1)
        }

        if (forbidden) {
            killMario(DeathReason.BOMBED_FORBIDDEN_BLOCK)
            return
        }
        if (marioInBlast) {
            killMario(DeathReason.EXPLOSION)
            return
        }
        if (status == Status.PLAYING && level.boss != null && bossDefeated) {
            dispelRemainingTargets()
        }
    }

    private fun damageBoss(amount: Int) {
        if (level.boss == null || bossHp <= 0) return
        bossHp = (bossHp - amount).coerceAtLeast(0)
        bossStunTicks = GameTuning.BOSS_STUN_TICKS
        bossInvulnTicks = 60
        bossBurstRemaining = 0
        emit(GameEvent.BossDamaged(bossHp, level.boss.x, level.boss.y))
        if (bossHp <= 0) {
            projectiles.removeAll { it.kind == PROJ_MAGIC || it.kind == PROJ_FIRE }
            dispelRemainingTargets()
        }
    }

    private fun dispelRemainingTargets() {
        val cells = ArrayList<Cell>()
        for (i in 0 until blocks.size) {
            if (blocks[i] == BlockKind.WOOD) {
                blocks[i] = BlockKind.NONE
                airborne[i] = false
                fallDist[i] = 0
                cells += Cell(i % width, i / width)
                activeSparkles += ActiveSparkle(i % width, i / width, tickCount)
            }
        }
        if (cells.isNotEmpty()) emit(GameEvent.Dispelled(cells))
    }

    private fun updateCannonsAndProjectiles() {
        val period = level.cannonPeriodTicks
        if (period > 0 && tickCount % period == (period / 3).coerceAtLeast(1)) {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val t = terrain[idx(x, y)]
                    if (t != Tile.CANNON_L && t != Tile.CANNON_R) continue
                    val dir = if (t == Tile.CANNON_R) 1 else -1
                    val sx = x + dir
                    if (!inBounds(sx, y)) continue
                    if (!canMarioEnter(sx, y)) continue
                    if (isLiquidTerrain(terrain[idx(sx, y)])) continue
                    projectiles += Projectile(sx, y, dx = dir, dy = 0, kind = PROJ_CANNON)
                    emit(GameEvent.CannonFired(x, y))
                }
            }
        }

        if (tickCount % GameTuning.PROJECTILE_STEP_TICKS != 0) return
        val old = projectiles.toList()
        val kept = ArrayList<Projectile>(old.size)
        for (p in old) {
            val nx = p.x + p.dx
            val ny = p.y + p.dy
            if (!inBounds(nx, ny)) continue
            val i = idx(nx, ny)
            val t = terrain[i]
            var absorbed = false
            when {
                isHardTerrain(t) || (t == Tile.GATE && !gatesOpen) -> absorbed = true
                t == Tile.WATER || t == Tile.LAVA -> {
                    activeSplashes += ActiveSplash(nx, ny, t == Tile.LAVA, tickCount)
                    absorbed = true
                }
                t == Tile.SWITCH -> {
                    gatesOpen = !gatesOpen
                    emit(GameEvent.SwitchToggled(gatesOpen))
                    absorbed = true
                }
                blocks[i] != BlockKind.NONE -> absorbed = true
            }
            if (absorbed) {
                emit(GameEvent.Thud(nx, ny))
                continue
            }
            kept += Projectile(nx, ny, p.dx, p.dy, p.kind)
            if (nx == marioX && ny == marioY) {
                killMario(
                    when (p.kind) {
                        PROJ_CANNON -> DeathReason.CANNONBALL
                        PROJ_FIRE -> DeathReason.FIREBALL
                        else -> DeathReason.MAGIC_BOLT
                    },
                )
            }
        }
        // Annihilate opposing cannonballs sharing a cell.
        val opposingPairs = HashSet<Projectile>()
        for (a in kept) {
            for (b in kept) {
                if (a !== b && a.x == b.x && a.y == b.y && a.dx != b.dx) {
                    opposingPairs += a
                    opposingPairs += b
                }
            }
        }
        if (opposingPairs.isNotEmpty()) kept.removeAll(opposingPairs)
        projectiles.clear()
        projectiles += kept
    }

    private fun checkProjectileContact() {
        if (status != Status.PLAYING) return
        val p = projectiles.firstOrNull { it.x == marioX && it.y == marioY } ?: return
        killMario(
            when (p.kind) {
                PROJ_CANNON -> DeathReason.CANNONBALL
                PROJ_FIRE -> DeathReason.FIREBALL
                else -> DeathReason.MAGIC_BOLT
            },
        )
    }

    private fun updateBoss() {
        val b = level.boss ?: return
        if (bossHp <= 0) return
        if (bossStunTicks > 0) bossStunTicks--
        if (bossInvulnTicks > 0) bossInvulnTicks--

        // Anti-softlock: boss conjures a bomb pickup if the player has none left.
        if (bombsLeft == 0 && bombs.isEmpty()) {
            bossAssistTimer++
            if (bossAssistTimer >= GameTuning.BOSS_BOMB_ASSIST_TICKS) {
                bossAssistTimer = 0
                val spawnSpots = buildList {
                    add(marioX to marioY)
                    for (dx in 1..4) {
                        add((marioX + dx) to marioY)
                        add((marioX - dx) to marioY)
                    }
                }
                for ((sx, sy) in spawnSpots) {
                    if (inBounds(sx, sy) && terrain[idx(sx, sy)] == Tile.EMPTY &&
                        blocks[idx(sx, sy)] == BlockKind.NONE &&
                        items[idx(sx, sy)] == ItemKind.NONE
                    ) {
                        items[idx(sx, sy)] = ItemKind.BOMB
                        emit(GameEvent.ItemSpawned(sx, sy, ItemKind.BOMB))
                        break
                    }
                }
            }
        } else {
            bossAssistTimer = 0
        }

        bossTimer++
        val period = b.periodTicks
        if (bossTimer >= period) {
            bossTimer = 0
            if (bossStunTicks <= 0) {
                bossBurstRemaining = 3
                bossBurstCooldown = 0
            }
        }

        // Periodically drop cover crates from configured drop points.
        bossDropTimer++
        if (bossDropTimer >= period / 2) {
            bossDropTimer = 0
            if (b.drops.isNotEmpty()) {
                val (dx, dy) = b.drops[bossDropIndex % b.drops.size]
                bossDropIndex++
                if (canBlockOccupy(dx, dy)) {
                    val i = idx(dx, dy)
                    blocks[i] = BlockKind.CRATE
                    placedBrick[i] = false
                    airborne[i] = false
                    fallDist[i] = 0
                    animFromX[i] = dx
                    animFromY[i] = dy
                    animStartTick[i] = tickCount
                    animDuration[i] = GameTuning.BLOCK_FALL_TICKS
                    emit(GameEvent.BlockPlaced(dx, dy))
                }
            }
        }

        if (bossBurstRemaining > 0) {
            bossBurstCooldown--
            if (bossBurstCooldown <= 0) {
                bossBurstCooldown = GameTuning.BOSS_BURST_SPACING
                bossBurstRemaining--
                val dir = if (marioX < b.x) -1 else 1
                val sx = if (dir < 0) b.x - 1 else b.x + 2
                val row = if (bossBurstRemaining % 2 == 0) b.y + 1 else b.y
                if (inBounds(sx, row) && canMarioEnter(sx, row) && terrain[idx(sx, row)] == Tile.EMPTY) {
                    val kind = if (b.type == "BOWSER") PROJ_FIRE else PROJ_MAGIC
                    projectiles += Projectile(sx, row, dx = dir, dy = 0, kind = kind)
                    emit(GameEvent.CannonFired(sx, row))
                }
            }
        }
    }

    private fun updateHedgehogs() {
        if (hedgehogs.isNotEmpty() && tickCount % GameTuning.HEDGEHOG_STEP_TICKS == 0) {
            for (h in hedgehogs) {
                val nx = h.x + h.dir
                val ny = h.y
                var canStep = inBounds(nx, ny) && canMarioEnter(nx, ny)
                if (canStep) {
                    val t = terrain[idx(nx, ny)]
                    if (isLiquidTerrain(t)) canStep = false
                }
                if (canStep && ny + 1 < height) {
                    val below = idx(nx, ny + 1)
                    val supported = isSupportTerrain(terrain[below]) || blocks[below] != BlockKind.NONE
                    if (!supported) canStep = false
                } else if (canStep) {
                    canStep = false
                }
                if (canStep) {
                    h.x = nx
                } else {
                    h.dir = -h.dir
                }
            }
        }
        checkHedgehogContact()
    }

    private fun checkHedgehogContact() {
        if (status != Status.PLAYING) return
        if (hedgehogs.any { it.x == marioX && it.y == marioY }) {
            killMario(DeathReason.HEDGEHOG)
        }
    }

    private fun checkPickupsAndRing() {
        val i = idx(marioX, marioY)
        if (blocks[i] == BlockKind.NONE) {
            when (items[i]) {
                ItemKind.COIN -> {
                    items[i] = ItemKind.NONE
                    coinsCollected++
                    emit(GameEvent.Coin(marioX, marioY, coinsCollected))
                }
                ItemKind.BOMB -> {
                    items[i] = ItemKind.NONE
                    bombsLeft++
                    emit(GameEvent.Pickup(marioX, marioY, ItemKind.BOMB))
                }
                ItemKind.LADDER -> {
                    items[i] = ItemKind.NONE
                    laddersLeft++
                    emit(GameEvent.Pickup(marioX, marioY, ItemKind.LADDER))
                }
                ItemKind.BRICK -> {
                    items[i] = ItemKind.NONE
                    bricksLeft++
                    emit(GameEvent.Pickup(marioX, marioY, ItemKind.BRICK))
                }
            }
        }

        if (warpCooldown <= 0 && terrain[i] == Tile.RING && !level.warpTo.isNullOrBlank()) {
            status = Status.WARPED
            statusTick = tickCount
            warpTargetId = level.warpTo
            emit(GameEvent.Warp(level.warpTo!!))
        }
    }

    private fun checkWinAndTimer() {
        if (level.timeLimitSec > 0 && tickCount >= level.timeLimitSec * GameTuning.FPS) {
            killMario(DeathReason.TIME_UP)
            return
        }
        if (targetTotal > 0 && remainingTargets == 0 && coinsCollected >= level.requiredCoins) {
            status = Status.WON
            statusTick = tickCount
            emit(
                GameEvent.Win(
                    ticks = tickCount,
                    coins = coinsCollected,
                    coinsTotal = coinsTotal,
                    bombsLeft = bombsLeft,
                    laddersLeft = laddersLeft,
                    bricksLeft = bricksLeft,
                    bossDefeated = level.boss == null || bossDefeated,
                ),
            )
        }
    }
}
