package com.geno1024.ai.mfbpa.game.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.geno1024.ai.mfbpa.game.AssetPackOverride
import com.geno1024.ai.mfbpa.game.BlockKind
import com.geno1024.ai.mfbpa.game.Cell
import com.geno1024.ai.mfbpa.game.FrameInput
import com.geno1024.ai.mfbpa.game.GameEngine
import com.geno1024.ai.mfbpa.game.GameEvent
import com.geno1024.ai.mfbpa.game.GameTuning
import com.geno1024.ai.mfbpa.game.ItemKind
import com.geno1024.ai.mfbpa.game.PROJ_CANNON
import com.geno1024.ai.mfbpa.game.PROJ_FIRE
import com.geno1024.ai.mfbpa.game.PROJ_MAGIC
import com.geno1024.ai.mfbpa.game.Status
import com.geno1024.ai.mfbpa.game.Theme
import com.geno1024.ai.mfbpa.game.Tile
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Custom 60 Hz fixed-timestep renderer & simulation host for Block Party.
 *
 * - All art is original pixel art drawn in code onto cached 16x16 (32x32 for bosses) bitmaps.
 * - Optional asset-pack PNG overrides are loaded from [setAssetOverrideDir] (never bundled).
 * - Simulation advances via fixed 1/60 s accumulator (max 5 catch-up ticks per frame); rendering
 *   interpolates Mario and blocks between grid positions for smooth 60 fps motion.
 */
class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    companion object {
        const val TILE_PX = 16
        private const val BOSS_PX = 32
        private const val STEP_NANOS = 1_000_000_000L / GameTuning.FPS
    }

    var engine: GameEngine? = null
        set(value) {
            field = value
            accumulatorNanos = 0.0
            lastFrameNanos = 0L
            postEndClock = 0
            ensureOffscreenBitmap(value)
            invalidate()
        }

    var inputSource: (() -> FrameInput)? = null
    var previewInputDown: () -> Boolean = { false }
    var showPreviews: Boolean = true
    var paused: Boolean = false
    var onEvents: ((List<GameEvent>) -> Unit)? = null

    private var overrideDir: File? = null
    private val overrideBitmapCache = HashMap<String, Bitmap?>()
    private var overrideCacheDir: File? = null

    private var offBitmap: Bitmap? = null
    private val offCanvas = Canvas()
    private val offPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = false
        isDither = false
    }
    private val spritePaint = Paint().apply {
        isFilterBitmap = false
        isDither = false
    }
    private val pixelPaint = Paint().apply { isFilterBitmap = false }
    private val tempSrcRect = Rect()
    private val tempDstRect = RectF()
    private val tempDstRect2 = RectF()
    private val fullDstRect = RectF()

    private val builtinSprites = HashMap<String, Bitmap>()
    private var builtinSpriteTheme: Theme? = null

    private var running = false
    private var lastFrameNanos = 0L
    private var accumulatorNanos = 0.0
    private var renderFrame = 0
    private var postEndClock = 0

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            stepAndDraw()
            postOnAnimation(this)
        }
    }

    init {
        isClickable = false
        isFocusable = false
        setBackgroundColor(Color.rgb(11, 21, 36))
    }

    fun setAssetOverrideDir(dir: File?) {
        if (overrideDir?.absolutePath != dir?.absolutePath) {
            overrideDir = dir
            overrideBitmapCache.clear()
            overrideCacheDir = dir
            invalidate()
        }
    }

    /** Clears cached override PNGs so files newly pushed over adb are picked up immediately. */
    fun refreshAssetOverrides() {
        overrideBitmapCache.clear()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        running = true
        lastFrameNanos = 0L
        postOnAnimation(frameRunnable)
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(frameRunnable)
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            lastFrameNanos = 0L
            removeCallbacks(frameRunnable)
            if (running) postOnAnimation(frameRunnable)
        } else {
            removeCallbacks(frameRunnable)
        }
    }

    private fun stepAndDraw() {
        val now = System.nanoTime()
        val last = lastFrameNanos
        lastFrameNanos = now
        if (last == 0L) {
            renderAndInvalidate()
            return
        }
        val dtNanos = (now - last).coerceIn(0L, 100_000_000L)
        val eng = engine
        if (eng != null && !paused) {
            if (eng.status == Status.PLAYING) {
                accumulatorNanos += dtNanos
                var ticks = 0
                while (accumulatorNanos >= STEP_NANOS && ticks < 5 && eng.status == Status.PLAYING) {
                    val input = inputSource?.invoke() ?: FrameInput()
                    eng.tick(input)
                    accumulatorNanos -= STEP_NANOS
                    ticks++
                }
                if (ticks == 5 && accumulatorNanos >= STEP_NANOS) {
                    accumulatorNanos = 0.0
                }
            } else {
                postEndClock += (dtNanos / 16_666_667.0).toInt().coerceAtLeast(1)
                postEndClock = postEndClock.coerceAtMost(10_000)
            }
            renderFrame++
        }
        if (eng != null) {
            val events = eng.drainEvents()
            if (events.isNotEmpty()) onEvents?.invoke(events)
        }
        renderAndInvalidate()
    }

    private fun renderAndInvalidate() {
        invalidate()
    }

    private fun ensureOffscreenBitmap(eng: GameEngine?) {
        if (eng == null) {
            offBitmap = null
            return
        }
        val w = eng.width * TILE_PX
        val h = eng.height * TILE_PX
        val existing = offBitmap
        if (existing == null || existing.width != w || existing.height != h) {
            offBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                offCanvas.setBitmap(it)
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine
        canvas.drawColor(Color.rgb(11, 21, 36))
        if (eng == null) return
        ensureOffscreenBitmap(eng)
        val bmp = offBitmap ?: return

        if (builtinSpriteTheme != eng.level.theme) {
            builtinSprites.clear()
            builtinSpriteTheme = eng.level.theme
        }

        drawWorldToOffscreen(eng, offCanvas)

        val vw = width.toFloat()
        val vh = height.toFloat()
        val scale = min(vw / bmp.width.toFloat(), vh / bmp.height.toFloat()).coerceAtLeast(0.1f)
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = (vw - drawW) * 0.5f
        val top = (vh - drawH) * 0.5f
        fullDstRect.set(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(bmp, null, fullDstRect, offPaint)

        // Subtle playfield frame.
        pixelPaint.style = Paint.Style.STROKE
        pixelPaint.strokeWidth = 2f
        pixelPaint.color = Color.argb(140, 90, 130, 180)
        canvas.drawRect(fullDstRect.left - 1f, fullDstRect.top - 1f, fullDstRect.right + 1f, fullDstRect.bottom + 1f, pixelPaint)
        pixelPaint.style = Paint.Style.FILL

        // Crisp screen-space boss HP bar above boss head.
        val boss = eng.level.boss
        if (boss != null && !eng.bossDefeated) {
            val bx = left + boss.x * TILE_PX * scale
            val by = top + (boss.y * TILE_PX - 10f) * scale
            val bw = 2 * TILE_PX * scale
            val bh = 6f * (scale / 3f).coerceIn(0.7f, 2.2f)
            pixelPaint.color = Color.argb(210, 12, 18, 28)
            canvas.drawRect(bx - 2f, by - 2f, bx + bw + 2f, by + bh + 2f, pixelPaint)
            val hpFrac = (eng.bossHp.toFloat() / max(1, boss.hp).toFloat()).coerceIn(0f, 1f)
            pixelPaint.color = when {
                eng.bossStunTicks > 0 -> Color.rgb(90, 220, 255)
                hpFrac > 0.5f -> Color.rgb(235, 68, 58)
                else -> Color.rgb(255, 150, 40)
            }
            canvas.drawRect(bx, by, bx + bw * hpFrac, by + bh, pixelPaint)
            // Segment ticks per HP point.
            pixelPaint.color = Color.argb(200, 20, 20, 20)
            for (i in 1 until boss.hp) {
                val sx = bx + bw * (i.toFloat() / boss.hp)
                canvas.drawRect(sx - 1f, by, sx + 1f, by + bh, pixelPaint)
            }
        }
    }

    // ---------------- Offscreen world composition ----------------

    private fun drawWorldToOffscreen(eng: GameEngine, c: Canvas) {
        val w = eng.width
        val h = eng.height
        // Sky/backdrop gradient per theme.
        val (skyTop, skyBottom) = skyColors(eng.level.theme)
        if (backdropShaderTheme != eng.level.theme || backdropShaderH != h) {
            backdropShader = LinearGradient(0f, 0f, 0f, h * TILE_PX.toFloat(), skyTop, skyBottom, Shader.TileMode.CLAMP)
            backdropShaderTheme = eng.level.theme
            backdropShaderH = h
        }
        pixelPaint.shader = backdropShader
        c.drawRect(0f, 0f, w * TILE_PX.toFloat(), h * TILE_PX.toFloat(), pixelPaint)
        pixelPaint.shader = null

        // Distant decorative theme silhouettes (clouds, stalactites, embers, stars).
        drawBackdropDetails(eng, c)

        // Pass 1: terrain + water/lava.
        for (y in 0 until h) {
            for (x in 0 until w) {
                val t = eng.terrain[y * w + x]
                val px = x * TILE_PX
                val py = y * TILE_PX
                when (t) {
                    Tile.SOLID -> drawSprite(c, "ground", eng.level.theme, px, py)
                    Tile.STEEL -> drawSprite(c, "steel", eng.level.theme, px, py)
                    Tile.WATER -> drawLiquid(c, px, py, lava = false, theme = eng.level.theme)
                    Tile.LAVA -> drawLiquid(c, px, py, lava = true, theme = eng.level.theme)
                    Tile.LADDER -> {
                        if (eng.level.theme == Theme.CASTLE || eng.level.theme == Theme.SHIP) {
                            // subtle backing grid for readability
                        }
                        drawSprite(c, "ladder", eng.level.theme, px, py)
                    }
                    Tile.SWITCH -> {
                        drawSprite(c, if (eng.gatesOpen) "switch_on" else "switch_off", eng.level.theme, px, py)
                    }
                    Tile.SWITCH_BROKEN -> drawSprite(c, "switch_broken", eng.level.theme, px, py)
                    Tile.GATE -> drawGate(c, px, py, eng.gatesOpen)
                    Tile.CANNON_L -> drawSprite(c, "cannon_l", eng.level.theme, px, py)
                    Tile.CANNON_R -> drawSprite(c, "cannon_r", eng.level.theme, px, py)
                    Tile.RING -> drawRing(c, px, py)
                    else -> Unit
                }
            }
        }

        // Signs sit on top of terrain/background (drawn as small wooden signposts).
        for (s in eng.level.signs) {
            drawSprite(c, "sign", eng.level.theme, s.x * TILE_PX, s.y * TILE_PX)
        }

        // Pass 2: items (coins, bomb/ladder/brick pickups).
        for (y in 0 until h) {
            for (x in 0 until w) {
                val item = eng.items[y * w + x]
                if (item == ItemKind.NONE) continue
                val bob = if (item == ItemKind.COIN) 0 else ((sin(renderFrame * 0.09 + x) * 1.2f).toInt())
                val px = x * TILE_PX
                val py = y * TILE_PX + bob
                when (item) {
                    ItemKind.COIN -> drawCoin(c, px, py)
                    ItemKind.BOMB -> drawPickupBadge(c, "bomb", px, py, accent = Color.rgb(255, 196, 60))
                    ItemKind.LADDER -> drawPickupBadge(c, "ladder", px, py, accent = Color.rgb(120, 235, 110))
                    ItemKind.BRICK -> drawPickupBadge(c, "brick", px, py, accent = Color.rgb(255, 130, 90))
                }
            }
        }

        // Pass 3: previews (ghost ladder & ghost brick) under live entities, over terrain.
        if (showPreviews && eng.status == Status.PLAYING) {
            val down = runCatching { previewInputDown() }.getOrDefault(false)
            val brickPv = eng.brickPreview(down)
            if (brickPv != null) {
                val gx = brickPv.cell.x * TILE_PX
                val gy = brickPv.cell.y * TILE_PX
                drawGhostRect(c, gx, gy, Color.rgb(110, 225, 255), fillAlpha = 75)
                if (brickPv.willStepUp) {
                    pixelPaint.color = Color.argb(200, 130, 240, 255)
                    val cx = gx + 8
                    c.drawRect((cx - 1).toFloat(), (gy - 5).toFloat(), (cx + 1).toFloat(), (gy - 1).toFloat(), pixelPaint)
                    c.drawRect((cx - 3).toFloat(), (gy - 4).toFloat(), (cx + 3).toFloat(), (gy - 3).toFloat(), pixelPaint)
                }
            }
            val ladderPv = eng.ladderPreviewCell(down)
            if (ladderPv != null) {
                drawGhostLadder(c, ladderPv.x * TILE_PX, ladderPv.y * TILE_PX)
            }
        }

        // Pass 4: blocks with interpolation (falling/pushing).
        val fracTick = (accumulatorNanos / STEP_NANOS.toDouble()).coerceIn(0.0, 1.0).toFloat()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                val b = eng.blocks[i]
                if (b == BlockKind.NONE) continue
                val t = (((eng.tickCount - eng.animStartTick[i]) + fracTick) / max(1, eng.animDuration[i])).coerceIn(0f, 1f)
                val fx = eng.animFromX[i] + (x - eng.animFromX[i]) * t
                val fy = eng.animFromY[i] + (y - eng.animFromY[i]) * t
                val px = (fx * TILE_PX).roundToInt()
                val py = (fy * TILE_PX).roundToInt()
                when (b) {
                    BlockKind.WOOD -> {
                        drawSprite(c, "wood", eng.level.theme, px, py)
                        if (eng.level.noBombTargets) drawNoBombMark(c, px, py)
                    }
                    BlockKind.CRATE -> {
                        drawSprite(c, if (eng.placedBrick[i]) "brick" else "crate", eng.level.theme, px, py)
                    }
                    BlockKind.IRON -> drawSprite(c, "iron", eng.level.theme, px, py)
                    BlockKind.ICE -> drawSprite(c, "ice", eng.level.theme, px, py)
                }
            }
        }

        // Pass 5: placed bombs.
        for (bomb in eng.bombs) {
            drawBomb(c, bomb.x * TILE_PX, bomb.y * TILE_PX, bomb.fuse)
        }

        // Pass 6: projectiles.
        for (p in eng.projectiles) {
            drawProjectile(c, p.x * TILE_PX, p.y * TILE_PX, p.kind, p.dx)
        }

        // Pass 7: hedgehogs.
        for (hog in eng.hedgehogs) {
            drawHedgehog(c, hog.x * TILE_PX, hog.y * TILE_PX, hog.dir)
        }

        // Pass 8: boss.
        val boss = eng.level.boss
        if (boss != null && !eng.bossDefeated) {
            drawBoss(eng, c)
        }

        // Pass 9: Mario.
        drawMario(eng, c, fracTick)

        // Pass 10: effects (explosions, splashes, sparkles).
        drawEffects(eng, c)
    }

    // ---------------- Palettes & sprite generation ----------------

    private fun skyColors(theme: Theme): Pair<Int, Int> = when (theme) {
        Theme.GRASS -> Color.rgb(92, 168, 235) to Color.rgb(176, 226, 250)
        Theme.ICE -> Color.rgb(16, 36, 72) to Color.rgb(44, 86, 134)
        Theme.SKY -> Color.rgb(72, 156, 238) to Color.rgb(186, 232, 255)
        Theme.LAVA -> Color.rgb(52, 14, 16) to Color.rgb(128, 40, 18)
        Theme.CASTLE -> Color.rgb(24, 20, 36) to Color.rgb(62, 46, 72)
        Theme.SHIP -> Color.rgb(14, 22, 38) to Color.rgb(36, 56, 84)
    }

    private var backdropShader: LinearGradient? = null
    private var backdropShaderTheme: Theme? = null
    private var backdropShaderH = 0

    private fun drawBackdropDetails(eng: GameEngine, c: Canvas) {
        val w = eng.width * TILE_PX
        val h = eng.height * TILE_PX
        when (eng.level.theme) {
            Theme.GRASS, Theme.SKY -> {
                pixelPaint.color = Color.argb(75, 255, 255, 255)
                for (i in 0 until 7) {
                    val cx = ((i * 97 + (renderFrame / 3)) % (w + 80)) - 40
                    val cy = 18 + (i * 37) % max(40, h / 3)
                    c.drawRect(cx.toFloat(), cy.toFloat(), (cx + 34).toFloat(), (cy + 10).toFloat(), pixelPaint)
                    c.drawRect((cx + 6).toFloat(), (cy - 6).toFloat(), (cx + 26).toFloat(), cy.toFloat(), pixelPaint)
                }
            }
            Theme.ICE -> {
                pixelPaint.color = Color.argb(50, 170, 230, 255)
                for (i in 0 until 24) {
                    val sx = (i * 61 + 13) % max(1, w)
                    val sy = ((i * 41 + renderFrame / 2) % max(1, h)).toFloat()
                    c.drawRect(sx.toFloat(), sy, (sx + 2).toFloat(), sy + 2f, pixelPaint)
                }
            }
            Theme.LAVA -> {
                pixelPaint.color = Color.argb(85, 255, 140, 40)
                for (i in 0 until 18) {
                    val sx = (i * 73 + 19) % max(1, w)
                    val sy = h - ((i * 53 + renderFrame) % max(1, h)).toFloat()
                    c.drawRect(sx.toFloat(), sy, (sx + 2).toFloat(), sy + 3f, pixelPaint)
                }
            }
            Theme.CASTLE -> {
                pixelPaint.color = Color.argb(40, 255, 200, 110)
                for (i in 0 until 8) {
                    val wx = (i * 67 + 28) % max(1, w - 16)
                    c.drawRect(wx.toFloat(), 40f, (wx + 10).toFloat(), 90f, pixelPaint)
                }
            }
            Theme.SHIP -> {
                pixelPaint.color = Color.argb(120, 255, 255, 220)
                for (i in 0 until 30) {
                    val sx = (i * 47 + 11) % max(1, w)
                    val sy = (i * 29 + 7) % max(1, h / 2)
                    if ((renderFrame / 15 + i) % 4 != 0) {
                        c.drawRect(sx.toFloat(), sy.toFloat(), (sx + 1.6f), (sy + 1.6f), pixelPaint)
                    }
                }
            }
        }
    }

    private fun drawSprite(c: Canvas, name: String, theme: Theme, px: Int, py: Int, size: Int = TILE_PX) {
        val bmp = overrideBitmap(name) ?: builtinSprite(name, theme)
        tempSrcRect.set(0, 0, bmp.width, bmp.height)
        tempDstRect.set(px.toFloat(), py.toFloat(), (px + size).toFloat(), (py + size).toFloat())
        c.drawBitmap(bmp, tempSrcRect, tempDstRect, spritePaint)
    }

    private fun overrideBitmap(name: String): Bitmap? {
        if (overrideDir == null) return null
        if (overrideCacheDir != overrideDir) {
            overrideBitmapCache.clear()
            overrideCacheDir = overrideDir
        }
        if (overrideBitmapCache.containsKey(name)) return overrideBitmapCache[name]
        val bmp = AssetPackOverride.decodeImage(overrideDir, name)
        overrideBitmapCache[name] = bmp
        return bmp
    }

    private fun newBitmap(w: Int, h: Int): Bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

    private fun fill(c: Canvas, x: Int, y: Int, w: Int, h: Int, color: Int) {
        pixelPaint.color = color
        c.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), pixelPaint)
    }

    private fun builtinSprite(name: String, theme: Theme): Bitmap {
        val key = "$name@${theme.name}"
        return builtinSprites.getOrPut(key) { buildBuiltinSprite(name, theme) }
    }

    private fun buildBuiltinSprite(name: String, theme: Theme): Bitmap {
        val isBoss = name == "kamek" || name == "bowser"
        val sz = if (isBoss) BOSS_PX else TILE_PX
        val bmp = newBitmap(sz, sz)
        val c = Canvas(bmp)
        when (name) {
            "ground" -> drawGroundTile(c, theme)
            "steel" -> drawSteelTile(c)
            "ladder" -> drawLadderTile(c, theme)
            "wood" -> drawWoodTile(c)
            "crate" -> drawCrateTile(c)
            "brick" -> drawBrickTile(c)
            "iron" -> drawIronTile(c)
            "ice" -> drawIceTile(c)
            "switch_on" -> drawSwitchTile(c, broken = false, open = true)
            "switch_off" -> drawSwitchTile(c, broken = false, open = false)
            "switch_broken" -> drawSwitchTile(c, broken = true, open = false)
            "cannon_l", "cannon_r" -> drawCannonTile(c, left = name == "cannon_l")
            "sign" -> drawSignTile(c)
            "mario" -> drawMarioSprite(c, pose = 0)
            "mario_climb" -> drawMarioSprite(c, pose = 1)
            "mario_win" -> drawMarioSprite(c, pose = 2)
            "mario_dead" -> drawMarioSprite(c, pose = 3)
            "kamek" -> drawKamekSprite(c)
            "bowser" -> drawBowserSprite(c)
            else -> Unit
        }
        return bmp
    }

    private fun drawGroundTile(c: Canvas, theme: Theme) {
        when (theme) {
            Theme.GRASS -> {
                fill(c, 0, 0, 16, 16, Color.rgb(132, 84, 44))
                fill(c, 1, 1, 14, 14, Color.rgb(158, 104, 56))
                fill(c, 0, 0, 16, 4, Color.rgb(64, 180, 56))
                fill(c, 0, 0, 16, 2, Color.rgb(110, 224, 78))
                fill(c, 2, 4, 3, 2, Color.rgb(64, 180, 56))
                fill(c, 9, 4, 4, 2, Color.rgb(64, 180, 56))
                fill(c, 4, 8, 2, 2, Color.rgb(118, 74, 38))
                fill(c, 11, 11, 3, 2, Color.rgb(118, 74, 38))
            }
            Theme.ICE -> {
                fill(c, 0, 0, 16, 16, Color.rgb(36, 74, 118))
                fill(c, 1, 1, 14, 14, Color.rgb(54, 104, 158))
                fill(c, 1, 1, 14, 3, Color.rgb(150, 224, 255))
                fill(c, 3, 6, 4, 2, Color.rgb(92, 162, 214))
                fill(c, 9, 10, 4, 2, Color.rgb(38, 78, 124))
            }
            Theme.SKY -> {
                fill(c, 0, 0, 16, 16, Color.rgb(176, 156, 120))
                fill(c, 1, 1, 14, 14, Color.rgb(238, 224, 186))
                fill(c, 0, 0, 16, 3, Color.rgb(255, 252, 236))
                fill(c, 0, 8, 16, 1, Color.rgb(198, 178, 140))
                fill(c, 7, 1, 1, 7, Color.rgb(198, 178, 140))
                fill(c, 11, 9, 1, 6, Color.rgb(198, 178, 140))
            }
            Theme.LAVA -> {
                fill(c, 0, 0, 16, 16, Color.rgb(52, 38, 42))
                fill(c, 1, 1, 14, 14, Color.rgb(74, 54, 58))
                fill(c, 2, 3, 5, 2, Color.rgb(96, 72, 74))
                fill(c, 10, 5, 2, 5, Color.rgb(230, 96, 30))
                fill(c, 9, 9, 3, 2, Color.rgb(255, 150, 40))
                fill(c, 4, 11, 2, 3, Color.rgb(210, 78, 26))
            }
            Theme.CASTLE -> {
                fill(c, 0, 0, 16, 16, Color.rgb(48, 46, 58))
                fill(c, 1, 1, 7, 6, Color.rgb(104, 100, 120))
                fill(c, 9, 1, 6, 6, Color.rgb(92, 88, 108))
                fill(c, 1, 8, 4, 7, Color.rgb(96, 92, 112))
                fill(c, 6, 8, 9, 7, Color.rgb(112, 108, 128))
                fill(c, 1, 1, 6, 1, Color.rgb(142, 138, 158))
            }
            Theme.SHIP -> {
                fill(c, 0, 0, 16, 16, Color.rgb(52, 64, 80))
                fill(c, 1, 1, 14, 14, Color.rgb(82, 98, 118))
                fill(c, 2, 2, 12, 2, Color.rgb(116, 134, 156))
                fill(c, 2, 2, 1, 1, Color.rgb(200, 214, 230))
                fill(c, 13, 2, 1, 1, Color.rgb(200, 214, 230))
                fill(c, 2, 13, 1, 1, Color.rgb(28, 36, 46))
                fill(c, 13, 13, 1, 1, Color.rgb(28, 36, 46))
                fill(c, 7, 5, 2, 6, Color.rgb(64, 78, 96))
            }
        }
    }

    private fun drawSteelTile(c: Canvas) {
        fill(c, 0, 0, 16, 16, Color.rgb(92, 102, 116))
        fill(c, 1, 1, 14, 14, Color.rgb(168, 180, 196))
        fill(c, 2, 2, 12, 2, Color.rgb(218, 228, 240))
        fill(c, 2, 2, 2, 12, Color.rgb(218, 228, 240))
        fill(c, 2, 12, 12, 2, Color.rgb(112, 124, 140))
        fill(c, 12, 2, 2, 12, Color.rgb(112, 124, 140))
        fill(c, 5, 5, 6, 6, Color.rgb(138, 150, 168))
    }

    private fun drawSignTile(c: Canvas) {
        fill(c, 7, 8, 2, 8, Color.rgb(96, 58, 26))
        fill(c, 1, 2, 14, 8, Color.rgb(104, 62, 28))
        fill(c, 2, 3, 12, 6, Color.rgb(198, 142, 74))
        fill(c, 2, 3, 12, 1, Color.rgb(232, 182, 112))
        fill(c, 4, 5, 8, 1, Color.rgb(110, 66, 28))
        fill(c, 5, 7, 6, 1, Color.rgb(110, 66, 28))
    }

    private fun drawLadderTile(c: Canvas, theme: Theme) {
        val rail = if (theme == Theme.SHIP || theme == Theme.CASTLE) Color.rgb(196, 170, 96) else Color.rgb(176, 112, 48)
        val railLight = if (theme == Theme.SHIP || theme == Theme.CASTLE) Color.rgb(232, 206, 128) else Color.rgb(214, 152, 80)
        val railDark = Color.rgb(96, 60, 24)
        fill(c, 2, 0, 3, 16, railDark)
        fill(c, 3, 0, 1, 16, rail)
        fill(c, 11, 0, 3, 16, railDark)
        fill(c, 12, 0, 1, 16, rail)
        for (y in intArrayOf(2, 6, 10, 14)) {
            fill(c, 4, y, 8, 2, rail)
            fill(c, 4, y, 8, 1, railLight)
        }
    }

    private fun drawWoodTile(c: Canvas) {
        // Magic target block: warm golden-orange with glowing rune border.
        fill(c, 0, 0, 16, 16, Color.rgb(112, 48, 16))
        fill(c, 1, 1, 14, 14, Color.rgb(228, 132, 40))
        fill(c, 2, 2, 12, 2, Color.rgb(255, 196, 86))
        fill(c, 2, 2, 2, 12, Color.rgb(255, 196, 86))
        fill(c, 2, 12, 12, 2, Color.rgb(176, 88, 24))
        fill(c, 12, 2, 2, 12, Color.rgb(176, 88, 24))
        // Magic diamond rune in center.
        fill(c, 7, 4, 2, 2, Color.rgb(255, 244, 180))
        fill(c, 5, 6, 6, 4, Color.rgb(255, 236, 150))
        fill(c, 7, 6, 2, 4, Color.rgb(196, 92, 28))
        fill(c, 7, 10, 2, 2, Color.rgb(255, 244, 180))
        // Corner studs.
        for ((x, y) in listOf(2 to 2, 12 to 2, 2 to 12, 12 to 12)) {
            fill(c, x, y, 2, 2, Color.rgb(120, 52, 16))
        }
    }

    private fun drawNoBombMark(c: Canvas, px: Int, py: Int) {
        // Small shield/lock badge indicating W cannot be bombed on this level.
        fill(c, px + 10, py + 10, 6, 6, Color.rgb(32, 24, 40))
        fill(c, px + 11, py + 11, 4, 4, Color.rgb(255, 86, 86))
        fill(c, px + 12, py + 12, 2, 2, Color.rgb(255, 230, 230))
    }

    private fun drawCrateTile(c: Canvas) {
        // Pushable wooden crate (non-target) with X brace.
        fill(c, 0, 0, 16, 16, Color.rgb(74, 44, 20))
        fill(c, 1, 1, 14, 14, Color.rgb(156, 102, 52))
        fill(c, 3, 3, 10, 10, Color.rgb(132, 82, 40))
        for (i in 0..9) {
            fill(c, 3 + i, 3 + i, 1, 1, Color.rgb(192, 136, 74))
            fill(c, 12 - i, 3 + i, 1, 1, Color.rgb(192, 136, 74))
            fill(c, 4 + i, 3 + i, 1, 1, Color.rgb(170, 114, 58))
        }
        fill(c, 1, 1, 14, 2, Color.rgb(196, 138, 78))
        fill(c, 1, 13, 14, 2, Color.rgb(110, 66, 30))
        fill(c, 1, 1, 2, 14, Color.rgb(186, 128, 70))
        fill(c, 13, 1, 2, 14, Color.rgb(110, 66, 30))
    }

    private fun drawBrickTile(c: Canvas) {
        // Player-placed masonry brick (static, unpushable) — classic staggered bricks.
        fill(c, 0, 0, 16, 16, Color.rgb(196, 178, 158)) // mortar
        // Row 1 bricks y=0..4
        fill(c, 0, 0, 7, 4, Color.rgb(182, 72, 48))
        fill(c, 8, 0, 8, 4, Color.rgb(172, 64, 42))
        // Row 2 y=5..9 offset
        fill(c, 0, 5, 3, 4, Color.rgb(172, 64, 42))
        fill(c, 4, 5, 7, 4, Color.rgb(192, 78, 52))
        fill(c, 12, 5, 4, 4, Color.rgb(172, 64, 42))
        // Row 3 y=10..14
        fill(c, 0, 10, 7, 4, Color.rgb(182, 72, 48))
        fill(c, 8, 10, 8, 4, Color.rgb(172, 64, 42))
        // Top highlights
        fill(c, 0, 0, 7, 1, Color.rgb(222, 108, 78))
        fill(c, 4, 5, 7, 1, Color.rgb(222, 108, 78))
        fill(c, 0, 10, 7, 1, Color.rgb(222, 108, 78))
        fill(c, 0, 15, 16, 1, Color.rgb(110, 96, 86))
    }

    private fun drawIronTile(c: Canvas) {
        fill(c, 0, 0, 16, 16, Color.rgb(38, 44, 54))
        fill(c, 1, 1, 14, 14, Color.rgb(92, 102, 118))
        fill(c, 2, 2, 12, 2, Color.rgb(146, 160, 180))
        fill(c, 2, 2, 2, 12, Color.rgb(146, 160, 180))
        fill(c, 3, 12, 11, 2, Color.rgb(52, 60, 72))
        fill(c, 12, 3, 2, 11, Color.rgb(52, 60, 72))
        fill(c, 5, 5, 6, 6, Color.rgb(70, 78, 92))
        for ((x, y) in listOf(2 to 2, 12 to 2, 2 to 12, 12 to 12)) {
            fill(c, x, y, 2, 2, Color.rgb(210, 220, 236))
        }
    }

    private fun drawIceTile(c: Canvas) {
        fill(c, 0, 0, 16, 16, Color.rgb(48, 122, 178))
        fill(c, 1, 1, 14, 14, Color.rgb(128, 214, 250))
        fill(c, 2, 2, 12, 12, Color.rgb(168, 234, 255))
        fill(c, 2, 2, 12, 2, Color.rgb(240, 252, 255))
        fill(c, 2, 2, 2, 12, Color.rgb(240, 252, 255))
        fill(c, 4, 8, 3, 1, Color.rgb(255, 255, 255))
        fill(c, 5, 7, 3, 1, Color.rgb(255, 255, 255))
        fill(c, 6, 6, 3, 1, Color.rgb(255, 255, 255))
        fill(c, 10, 10, 2, 2, Color.rgb(110, 194, 238))
    }

    private fun drawSwitchTile(c: Canvas, broken: Boolean, open: Boolean) {
        // Pedestal base
        fill(c, 2, 12, 12, 4, Color.rgb(64, 68, 80))
        fill(c, 3, 11, 10, 2, Color.rgb(108, 114, 132))
        if (broken) {
            fill(c, 4, 8, 3, 3, Color.rgb(120, 122, 132))
            fill(c, 9, 9, 4, 2, Color.rgb(100, 102, 112))
            fill(c, 5, 4, 2, 3, Color.rgb(88, 90, 100))
            fill(c, 10, 5, 2, 3, Color.rgb(88, 90, 100))
            fill(c, 7, 7, 2, 4, Color.rgb(50, 52, 60))
        } else {
            val gemDark = if (open) Color.rgb(30, 150, 60) else Color.rgb(180, 40, 40)
            val gemLight = if (open) Color.rgb(110, 255, 130) else Color.rgb(255, 100, 100)
            val gemMid = if (open) Color.rgb(60, 215, 92) else Color.rgb(232, 64, 64)
            fill(c, 6, 3, 4, 1, gemLight)
            fill(c, 4, 4, 8, 7, gemDark)
            fill(c, 5, 4, 6, 6, gemMid)
            fill(c, 5, 5, 3, 2, gemLight)
            fill(c, 3, 6, 10, 3, gemDark)
            fill(c, 4, 6, 8, 2, gemMid)
        }
    }

    private fun drawGate(c: Canvas, px: Int, py: Int, open: Boolean) {
        if (open) {
            // Retracted side bars + green lamp
            fill(c, px, py, 2, 16, Color.rgb(130, 144, 164))
            fill(c, px + 14, py, 2, 16, Color.rgb(130, 144, 164))
            fill(c, px + 5, py + 2, 6, 3, Color.rgb(40, 90, 50))
            fill(c, px + 6, py + 3, 4, 1, Color.rgb(110, 255, 130))
        } else {
            fill(c, px, py, 16, 3, Color.rgb(96, 106, 122))
            fill(c, px, py + 13, 16, 3, Color.rgb(76, 84, 98))
            for (bx in intArrayOf(2, 6, 10, 14)) {
                fill(c, px + bx - 1, py + 3, 2, 10, Color.rgb(152, 164, 184))
                fill(c, px + bx - 1, py + 3, 1, 10, Color.rgb(214, 224, 240))
            }
            fill(c, px + 5, py + 6, 6, 4, Color.rgb(90, 30, 30))
            fill(c, px + 6, py + 7, 4, 2, Color.rgb(255, 80, 80))
        }
    }

    private fun drawCannonTile(c: Canvas, left: Boolean) {
        val body = Color.rgb(52, 58, 68)
        val light = Color.rgb(102, 112, 128)
        val dark = Color.rgb(24, 28, 34)
        if (left) {
            fill(c, 1, 4, 13, 9, dark)
            fill(c, 2, 5, 12, 7, body)
            fill(c, 2, 5, 12, 2, light)
            fill(c, 0, 6, 3, 5, Color.rgb(12, 14, 18))
            fill(c, 10, 3, 5, 11, dark)
            fill(c, 11, 4, 4, 9, Color.rgb(72, 80, 94))
        } else {
            fill(c, 2, 4, 13, 9, dark)
            fill(c, 2, 5, 12, 7, body)
            fill(c, 2, 5, 12, 2, light)
            fill(c, 13, 6, 3, 5, Color.rgb(12, 14, 18))
            fill(c, 1, 3, 5, 11, dark)
            fill(c, 1, 4, 4, 9, Color.rgb(72, 80, 94))
        }
        fill(c, 4, 13, 8, 3, Color.rgb(84, 60, 36))
    }

    private fun drawLiquid(c: Canvas, px: Int, py: Int, lava: Boolean, theme: Theme) {
        val phase = (renderFrame / 14 + px / 8) % 4
        if (lava) {
            fill(c, px, py, 16, 16, Color.rgb(212, 62, 20))
            fill(c, px, py + 4, 16, 12, Color.rgb(236, 92, 22))
            val wy = py + if (phase % 2 == 0) 0 else 1
            fill(c, px, wy, 16, 3, Color.rgb(255, 204, 64))
            fill(c, px + ((phase * 3) % 10), py + 7, 3, 2, Color.rgb(255, 184, 50))
            fill(c, px + ((phase * 5 + 6) % 12), py + 11, 2, 2, Color.rgb(170, 36, 14))
        } else {
            fill(c, px, py, 16, 16, Color.rgb(32, 108, 204))
            fill(c, px, py + 4, 16, 12, Color.rgb(42, 128, 222))
            val wy = py + if (phase % 2 == 0) 0 else 1
            fill(c, px, wy, 16, 2, Color.rgb(140, 214, 255))
            fill(c, px + ((phase * 4) % 12), py + 6, 4, 1, Color.rgb(96, 178, 246))
            fill(c, px + ((phase * 3 + 5) % 12), py + 11, 3, 1, Color.rgb(28, 92, 182))
        }
    }

    private fun drawRing(c: Canvas, px: Int, py: Int) {
        val pulse = abs(sin(renderFrame * 0.06f))
        val rw = (4f + 9f * pulse)
        val cx = px + 8f
        val cy = py + 8f
        pixelPaint.style = Paint.Style.STROKE
        pixelPaint.strokeWidth = 3f
        pixelPaint.color = Color.argb(90, 120, 255, 240)
        tempDstRect2.set(cx - rw / 2 - 2, cy - 7, cx + rw / 2 + 2, cy + 7)
        c.drawOval(tempDstRect2, pixelPaint)
        pixelPaint.strokeWidth = 2.2f
        pixelPaint.color = Color.rgb(255, 224, 90)
        tempDstRect2.set(cx - rw / 2, cy - 6, cx + rw / 2, cy + 6)
        c.drawOval(tempDstRect2, pixelPaint)
        pixelPaint.style = Paint.Style.FILL
        pixelPaint.color = Color.rgb(255, 250, 200)
        c.drawRect(cx - 1f, py + 1f, cx + 1f, py + 3f, pixelPaint)
        c.drawRect(cx - 1f, py + 13f, cx + 1f, py + 15f, pixelPaint)
    }

    private fun drawCoin(c: Canvas, px: Int, py: Int) {
        val spin = abs(sin(renderFrame * 0.08f))
        val cw = (3f + 8f * spin).toInt()
        val x0 = px + 8 - cw / 2
        fill(c, x0 - 1, py + 3, cw + 2, 11, Color.rgb(150, 92, 12))
        fill(c, x0, py + 4, cw, 9, Color.rgb(255, 204, 42))
        if (cw >= 5) fill(c, x0 + 2, py + 5, 2, 7, Color.rgb(255, 246, 170))
        fill(c, x0, py + 4, cw, 1, Color.rgb(255, 240, 150))
    }

    private fun drawPickupBadge(c: Canvas, icon: String, px: Int, py: Int, accent: Int) {
        // Rounded-look dark capsule + icon + green '+' corner so pickups never look like placed blocks.
        fill(c, px + 1, py + 1, 14, 14, Color.argb(210, 22, 34, 50))
        fill(c, px + 2, py, 12, 16, Color.argb(210, 22, 34, 50))
        when (icon) {
            "bomb" -> {
                fill(c, px + 4, py + 5, 8, 8, Color.rgb(34, 36, 44))
                fill(c, px + 5, py + 6, 3, 3, Color.rgb(120, 130, 150))
                fill(c, px + 7, py + 3, 3, 2, accent)
            }
            "ladder" -> {
                fill(c, px + 4, py + 2, 2, 12, accent)
                fill(c, px + 10, py + 2, 2, 12, accent)
                for (ry in intArrayOf(4, 8, 12)) fill(c, px + 5, py + ry, 6, 1, accent)
            }
            "brick" -> {
                fill(c, px + 3, py + 5, 10, 8, Color.rgb(190, 78, 52))
                fill(c, px + 3, py + 8, 10, 1, Color.rgb(230, 206, 180))
                fill(c, px + 7, py + 5, 1, 3, Color.rgb(230, 206, 180))
                fill(c, px + 5, py + 9, 1, 4, Color.rgb(230, 206, 180))
            }
        }
        // Green '+' badge at top-right.
        fill(c, px + 10, py + 1, 6, 6, Color.rgb(20, 60, 24))
        fill(c, px + 12, py + 2, 2, 4, Color.rgb(110, 255, 120))
        fill(c, px + 11, py + 3, 4, 2, Color.rgb(110, 255, 120))
    }

    private fun drawBomb(c: Canvas, px: Int, py: Int, fuse: Int) {
        val blink = fuse < 35 && (fuse / 4) % 2 == 0
        val body = if (blink) Color.rgb(230, 60, 50) else Color.rgb(30, 32, 42)
        fill(c, px + 4, py + 6, 9, 9, Color.rgb(12, 14, 20))
        fill(c, px + 3, py + 7, 11, 7, Color.rgb(12, 14, 20))
        fill(c, px + 4, py + 7, 9, 7, body)
        fill(c, px + 5, py + 8, 2, 2, Color.rgb(140, 150, 170))
        fill(c, px + 7, py + 4, 3, 2, Color.rgb(150, 120, 80))
        fill(c, px + 9, py + 2, 3, 2, Color.rgb(160, 130, 90))
        if ((renderFrame / 3) % 2 == 0) {
            fill(c, px + 11, py, 3, 3, Color.rgb(255, 230, 90))
            fill(c, px + 12, py + 1, 1, 1, Color.rgb(255, 255, 255))
        } else {
            fill(c, px + 10, py + 1, 4, 2, Color.rgb(255, 140, 30))
        }
    }

    private fun drawProjectile(c: Canvas, px: Int, py: Int, kind: Int, dx: Int) {
        when (kind) {
            PROJ_CANNON -> {
                fill(c, px + 2, py + 4, 12, 9, Color.rgb(16, 18, 24))
                fill(c, px + 4, py + 2, 8, 13, Color.rgb(16, 18, 24))
                fill(c, px + 3, py + 4, 10, 9, Color.rgb(44, 48, 60))
                fill(c, px + 5, py + 4, 3, 3, Color.rgb(170, 182, 204))
            }
            PROJ_FIRE -> {
                val flip = (renderFrame / 3) % 2 == 0
                fill(c, px + 1, py + 4, 14, 9, Color.rgb(230, 70, 16))
                fill(c, px + 3, py + 2, 10, 13, Color.rgb(255, 120, 24))
                fill(c, px + 4, py + 4, 8, 9, Color.rgb(255, 220, 70))
                fill(c, px + 6, py + 6, 4, 5, Color.rgb(255, 252, 210))
                val tailX = if (dx >= 0) px else px + 13
                if (flip) fill(c, tailX, py + 6, 3, 5, Color.rgb(255, 90, 20))
            }
            else -> { // PROJ_MAGIC and fallback
                val r = if ((renderFrame / 4) % 2 == 0) 6 else 5
                val cx = px + 8
                val cy = py + 8
                fill(c, cx - r, cy - 2, r * 2, 4, Color.rgb(226, 80, 255))
                fill(c, cx - 2, cy - r, 4, r * 2, Color.rgb(226, 80, 255))
                fill(c, cx - 3, cy - 3, 6, 6, Color.rgb(120, 240, 255))
                fill(c, cx - 1, cy - 1, 2, 2, Color.rgb(255, 255, 255))
            }
        }
    }

    private fun drawHedgehog(c: Canvas, px: Int, py: Int, dir: Int) {
        val body = Color.rgb(176, 52, 120)
        val dark = Color.rgb(110, 24, 74)
        val spike = Color.rgb(242, 238, 248)
        // Spikes around silhouette
        for (sx in intArrayOf(3, 6, 9, 12)) {
            fill(c, px + sx, py + 1, 2, 3, spike)
        }
        fill(c, px + 1, py + 4, 2, 6, spike)
        fill(c, px + 13, py + 4, 2, 6, spike)
        fill(c, px + 2, py + 4, 12, 10, dark)
        fill(c, px + 3, py + 5, 10, 8, body)
        fill(c, px + 4, py + 6, 3, 2, Color.rgb(224, 110, 176))
        // Eyes facing travel direction
        val ex = if (dir >= 0) px + 8 else px + 4
        fill(c, ex, py + 8, 2, 3, Color.rgb(255, 255, 255))
        fill(c, if (dir >= 0) ex + 1 else ex, py + 9, 1, 2, Color.rgb(20, 16, 28))
        // Feet
        val step = (renderFrame / 8) % 2 == 0
        fill(c, px + (if (step) 3 else 4), py + 14, 3, 2, Color.rgb(40, 24, 36))
        fill(c, px + (if (step) 10 else 9), py + 14, 3, 2, Color.rgb(40, 24, 36))
    }

    private fun drawBoss(eng: GameEngine, c: Canvas) {
        val boss = eng.level.boss ?: return
        val bob = (sin(renderFrame * 0.08f) * 2f).toInt()
        val px = boss.x * TILE_PX
        val py = boss.y * TILE_PX + bob
        val spriteName = if (boss.type == "BOWSER") "bowser" else "kamek"
        val bmp = overrideBitmap(spriteName) ?: builtinSprite(spriteName, eng.level.theme)
        // Invulnerability blink after being hit.
        if (eng.bossInvulnTicks > 0 && (eng.bossInvulnTicks / 4) % 2 == 0) {
            spritePaint.alpha = 150
        } else {
            spritePaint.alpha = 255
        }
        val faceLeft = eng.marioX <= boss.x + 1
        c.save()
        if (!faceLeft) {
            c.scale(-1f, 1f, px + 16f, py + 16f)
        }
        tempSrcRect.set(0, 0, bmp.width, bmp.height)
        tempDstRect.set(px.toFloat(), py.toFloat(), (px + BOSS_PX).toFloat(), (py + BOSS_PX).toFloat())
        c.drawBitmap(bmp, tempSrcRect, tempDstRect, spritePaint)
        c.restore()
        spritePaint.alpha = 255

        if (eng.bossStunTicks > 0) {
            // Stun stars orbiting boss head (vulnerability window indicator).
            for (i in 0..2) {
                val ang = (renderFrame * 0.15f) + i * 2.09f
                val sx = (px + 16 + kotlin.math.cos(ang) * 14).toInt()
                val sy = (py + 2 + sin(ang) * 3).toInt()
                fill(c, sx - 1, sy - 1, 3, 3, Color.rgb(255, 232, 80))
            }
        }
    }

    private fun drawMario(eng: GameEngine, c: Canvas, fracTick: Float) {
        val t = (((eng.tickCount - eng.marioAnimTick) + fracTick) / max(1, eng.marioAnimDuration)).coerceIn(0f, 1f)
        val fx = eng.marioFromX + (eng.marioX - eng.marioFromX) * t
        val fy = eng.marioFromY + (eng.marioY - eng.marioFromY) * t
        val px = (fx * TILE_PX).roundToInt()
        val py = (fy * TILE_PX).roundToInt()

        val poseName = when (eng.status) {
            Status.DEAD -> "mario_dead"
            Status.WON -> "mario_win"
            Status.WARPED -> "mario_win"
            Status.PLAYING -> if (eng.onLadder || eng.terrain[eng.marioY * eng.width + eng.marioX] == Tile.LADDER) "mario_climb" else "mario"
        }
        val bmp = overrideBitmap(poseName) ?: builtinSprite(poseName, eng.level.theme)
        tempSrcRect.set(0, 0, bmp.width, bmp.height)
        tempDstRect.set(px.toFloat(), py.toFloat(), (px + TILE_PX).toFloat(), (py + TILE_PX).toFloat())
        c.save()
        // Mario sprites are drawn facing RIGHT by default; mirror when facing left (except climb pose).
        val mirror = eng.facing < 0 && poseName != "mario_climb"
        if (mirror) {
            c.scale(-1f, 1f, px + 8f, py + 8f)
        }
        c.drawBitmap(bmp, tempSrcRect, tempDstRect, spritePaint)
        c.restore()
    }

    private fun drawMarioSprite(c: Canvas, pose: Int) {
        val cap = Color.rgb(224, 42, 36)
        val capDark = Color.rgb(156, 22, 22)
        val skin = Color.rgb(255, 204, 158)
        val hair = Color.rgb(96, 52, 24)
        val overall = Color.rgb(42, 96, 214)
        val shoe = Color.rgb(92, 48, 22)
        val white = Color.rgb(250, 250, 255)

        when (pose) {
            0 -> { // standing/walking facing right
                fill(c, 4, 1, 8, 3, cap)
                fill(c, 3, 3, 11, 2, cap)
                fill(c, 4, 1, 6, 1, Color.rgb(255, 100, 80))
                fill(c, 4, 5, 8, 4, skin)
                fill(c, 4, 5, 2, 4, hair)
                fill(c, 9, 5, 1, 2, hair) // eye
                fill(c, 10, 6, 3, 2, skin) // nose
                fill(c, 8, 8, 3, 1, hair) // mustache
                fill(c, 3, 9, 10, 3, cap)
                fill(c, 5, 10, 6, 4, overall)
                fill(c, 4, 9, 2, 3, cap)
                fill(c, 10, 9, 2, 3, cap)
                fill(c, 2, 11, 3, 2, white) // left glove
                fill(c, 11, 10, 3, 2, white) // right glove
                fill(c, 4, 13, 4, 2, overall)
                fill(c, 8, 13, 4, 2, overall)
                fill(c, 3, 15, 5, 1, shoe)
                fill(c, 8, 15, 5, 1, shoe)
            }
            1 -> { // climbing (back to camera, hands gripping rungs)
                fill(c, 4, 1, 8, 4, cap)
                fill(c, 3, 3, 10, 2, capDark)
                fill(c, 5, 5, 6, 2, hair)
                fill(c, 3, 7, 10, 4, cap)
                fill(c, 5, 8, 6, 6, overall)
                fill(c, 6, 10, 1, 1, Color.rgb(255, 220, 80))
                fill(c, 9, 10, 1, 1, Color.rgb(255, 220, 80))
                fill(c, 1, 5, 3, 3, white)
                fill(c, 12, 5, 3, 3, white)
                fill(c, 2, 8, 2, 3, cap)
                fill(c, 12, 8, 2, 3, cap)
                fill(c, 4, 13, 4, 2, overall)
                fill(c, 8, 13, 4, 2, overall)
                fill(c, 3, 15, 5, 1, shoe)
                fill(c, 8, 15, 5, 1, shoe)
            }
            2 -> { // win: fist pumped in the air
                fill(c, 11, 0, 3, 3, white)
                fill(c, 11, 3, 2, 5, cap)
                fill(c, 4, 3, 8, 3, cap)
                fill(c, 3, 5, 11, 1, cap)
                fill(c, 4, 6, 8, 3, skin)
                fill(c, 4, 6, 2, 3, hair)
                fill(c, 9, 6, 1, 2, hair)
                fill(c, 3, 9, 10, 3, cap)
                fill(c, 5, 10, 6, 4, overall)
                fill(c, 4, 13, 4, 2, overall)
                fill(c, 8, 13, 4, 2, overall)
                fill(c, 3, 15, 5, 1, shoe)
                fill(c, 8, 15, 5, 1, shoe)
            }
            3 -> { // dead: wide eyes, hands on cheeks, x_x feel
                fill(c, 4, 2, 8, 3, cap)
                fill(c, 3, 4, 10, 2, cap)
                fill(c, 4, 6, 8, 4, skin)
                fill(c, 5, 6, 2, 2, white)
                fill(c, 9, 6, 2, 2, white)
                fill(c, 6, 7, 1, 1, Color.rgb(20, 20, 20))
                fill(c, 10, 7, 1, 1, Color.rgb(20, 20, 20))
                fill(c, 6, 9, 4, 1, Color.rgb(180, 40, 40))
                fill(c, 1, 6, 3, 3, white)
                fill(c, 12, 6, 3, 3, white)
                fill(c, 3, 10, 10, 3, cap)
                fill(c, 5, 11, 6, 4, overall)
                fill(c, 3, 15, 5, 1, shoe)
                fill(c, 8, 15, 5, 1, shoe)
            }
        }
    }

    private fun drawKamekSprite(c: Canvas) {
        val robe = Color.rgb(40, 102, 226)
        val robeDark = Color.rgb(22, 58, 148)
        val robeLight = Color.rgb(92, 156, 255)
        val skin = Color.rgb(255, 218, 150)
        // Pointed hat
        fill(c, 13, 1, 5, 3, robe)
        fill(c, 11, 4, 9, 4, robe)
        fill(c, 8, 8, 15, 3, robeDark)
        fill(c, 9, 8, 14, 2, robe)
        // Face + white beard
        fill(c, 10, 11, 11, 7, skin)
        fill(c, 8, 13, 4, 4, Color.rgb(250, 250, 255)) // beard side
        fill(c, 9, 16, 14, 6, Color.rgb(244, 246, 252))
        fill(c, 12, 22, 8, 3, Color.rgb(224, 228, 240))
        // Glasses
        fill(c, 11, 12, 5, 4, Color.rgb(40, 40, 50))
        fill(c, 12, 13, 3, 2, Color.rgb(210, 240, 255))
        fill(c, 17, 12, 5, 4, Color.rgb(40, 40, 50))
        fill(c, 18, 13, 3, 2, Color.rgb(210, 240, 255))
        // Robe body
        fill(c, 8, 21, 17, 10, robe)
        fill(c, 9, 22, 5, 8, robeLight)
        fill(c, 8, 29, 17, 2, robeDark)
        // Arm + wand to the left
        fill(c, 4, 21, 5, 4, robe)
        fill(c, 3, 19, 3, 3, skin)
        fill(c, 3, 6, 2, 14, Color.rgb(140, 90, 40))
        // Wand star
        fill(c, 1, 3, 6, 3, Color.rgb(255, 220, 60))
        fill(c, 3, 1, 2, 7, Color.rgb(255, 220, 60))
        fill(c, 3, 3, 2, 3, Color.rgb(255, 255, 220))
    }

    private fun drawBowserSprite(c: Canvas) {
        val green = Color.rgb(64, 178, 62)
        val greenDark = Color.rgb(34, 110, 36)
        val yellow = Color.rgb(240, 196, 74)
        val mane = Color.rgb(214, 48, 32)
        val shell = Color.rgb(40, 128, 48)
        // Horns & head
        fill(c, 20, 1, 3, 4, Color.rgb(250, 246, 226))
        fill(c, 26, 2, 3, 4, Color.rgb(250, 246, 226))
        fill(c, 18, 4, 12, 9, mane) // hair
        fill(c, 21, 5, 10, 8, yellow) // face
        fill(c, 26, 9, 5, 4, Color.rgb(252, 214, 110)) // snout
        fill(c, 26, 9, 1, 2, Color.rgb(60, 40, 20))
        fill(c, 24, 7, 2, 2, Color.rgb(30, 30, 30)) // eye
        fill(c, 24, 6, 4, 1, mane) // brow
        fill(c, 25, 13, 5, 2, Color.rgb(250, 250, 250)) // fangs
        // Spiked shell on right
        fill(c, 20, 14, 12, 16, shell)
        fill(c, 22, 16, 8, 12, green)
        for ((sx, sy) in listOf(24 to 13, 29 to 14, 30 to 21, 24 to 28)) {
            fill(c, sx, sy, 3, 3, Color.rgb(248, 248, 240))
        }
        // Belly + body facing left
        fill(c, 11, 14, 11, 16, yellow)
        fill(c, 11, 17, 11, 1, Color.rgb(200, 152, 44))
        fill(c, 11, 21, 11, 1, Color.rgb(200, 152, 44))
        fill(c, 11, 25, 11, 1, Color.rgb(200, 152, 44))
        // Arm/claw forward (left)
        fill(c, 5, 16, 8, 5, yellow)
        fill(c, 3, 16, 3, 5, Color.rgb(250, 250, 240))
        fill(c, 7, 14, 4, 3, greenDark)
        // Spiked collar
        fill(c, 15, 13, 8, 3, Color.rgb(40, 40, 48))
        fill(c, 16, 12, 2, 2, Color.rgb(230, 230, 240))
        fill(c, 20, 12, 2, 2, Color.rgb(230, 230, 240))
        // Legs
        fill(c, 12, 29, 7, 3, green)
        fill(c, 22, 29, 7, 3, greenDark)
        fill(c, 11, 31, 8, 1, Color.rgb(250, 250, 240))
    }

    // ---------------- Ghost previews & effects ----------------

    private fun drawGhostRect(c: Canvas, px: Int, py: Int, color: Int, fillAlpha: Int) {
        pixelPaint.color = Color.argb(fillAlpha, Color.red(color), Color.green(color), Color.blue(color))
        pixelPaint.style = Paint.Style.FILL
        c.drawRect(px.toFloat(), py.toFloat(), (px + 16).toFloat(), (py + 16).toFloat(), pixelPaint)
        pixelPaint.color = Color.argb(175, Color.red(color), Color.green(color), Color.blue(color))
        pixelPaint.style = Paint.Style.STROKE
        pixelPaint.strokeWidth = 1.2f
        c.drawRect(px + 0.6f, py + 0.6f, px + 15.4f, py + 15.4f, pixelPaint)
        pixelPaint.style = Paint.Style.FILL
    }

    private fun drawGhostLadder(c: Canvas, px: Int, py: Int) {
        val a = 125
        fill(c, px + 2, py, 2, 16, Color.argb(a, 130, 255, 130))
        fill(c, px + 12, py, 2, 16, Color.argb(a, 130, 255, 130))
        for (ry in intArrayOf(2, 6, 10, 14)) {
            fill(c, px + 4, py + ry, 8, 1, Color.argb(a, 130, 255, 130))
        }
        pixelPaint.color = Color.argb(150, 110, 240, 120)
        pixelPaint.style = Paint.Style.STROKE
        pixelPaint.strokeWidth = 1f
        c.drawRect(px + 0.5f, py + 0.5f, px + 15.5f, py + 15.5f, pixelPaint)
        pixelPaint.style = Paint.Style.FILL
    }

    private fun drawEffects(eng: GameEngine, c: Canvas) {
        val extra = if (eng.status == Status.PLAYING) 0 else postEndClock
        for (ex in eng.activeExplosions) {
            val age = eng.tickCount - ex.startTick + extra
            if (age > 26) continue
            val p = (age / 26f).coerceIn(0f, 1f)
            for (cell in ex.cells) {
                val px = cell.x * TILE_PX
                val py = cell.y * TILE_PX
                val alphaOuter = ((1f - p) * 210).toInt()
                fill(c, px, py, 16, 16, Color.argb(alphaOuter, 255, 96, 24))
                val inset = (p * 5).toInt().coerceIn(0, 5)
                fill(c, px + inset, py + inset, 16 - inset * 2, 16 - inset * 2,
                    Color.argb(((1f - p) * 240).toInt(), 255, 224, 90))
                if (p < 0.45f) {
                    fill(c, px + 4, py + 4, 8, 8, Color.argb(220, 255, 252, 220))
                }
            }
        }
        for (sp in eng.activeSplashes) {
            val age = eng.tickCount - sp.startTick + extra
            if (age > 32) continue
            val px = sp.x * TILE_PX
            val py = sp.y * TILE_PX
            val col = if (sp.lava) Color.rgb(255, 190, 50) else Color.rgb(160, 228, 255)
            pixelPaint.color = col
            for (i in 0..5) {
                val vx = (i - 2.5f) * 0.7f
                val vy = -2.6f - (i % 3) * 0.5f
                val dx = (8 + vx * age * 0.35f).toInt()
                val dy = (12 + vy * age * 0.35f + 0.07f * age * age * 0.06f).toInt()
                c.drawRect((px + dx).toFloat(), (py + dy).toFloat(), (px + dx + 2).toFloat(), (py + dy + 2).toFloat(), pixelPaint)
            }
        }
        for (s in eng.activeSparkles) {
            val age = eng.tickCount - s.startTick + extra
            if (age > 24) continue
            val px = s.x * TILE_PX + 8
            val py = s.y * TILE_PX + 8
            val r = (2 + age * 0.25f).toInt().coerceAtMost(6)
            pixelPaint.color = Color.argb(((1f - age / 24f) * 230).toInt(), 255, 248, 170)
            c.drawRect((px - 1).toFloat(), (py - r).toFloat(), (px + 1).toFloat(), (py + r).toFloat(), pixelPaint)
            c.drawRect((px - r).toFloat(), (py - 1).toFloat(), (px + r).toFloat(), (py + 1).toFloat(), pixelPaint)
        }
    }
}
