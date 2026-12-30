package com.geno1024.ai.mfbpa.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geno1024.ai.mfbpa.game.MapNode
import com.geno1024.ai.mfbpa.game.ProgressData
import com.geno1024.ai.mfbpa.game.Theme
import com.geno1024.ai.mfbpa.game.WorldMap
import com.geno1024.ai.mfbpa.game.campaign.Campaign
import com.geno1024.ai.mfbpa.ui.theme.BpGold
import com.geno1024.ai.mfbpa.ui.theme.BpGrass
import com.geno1024.ai.mfbpa.ui.theme.BpSkyDeep
import com.geno1024.ai.mfbpa.ui.theme.BpSurface
import com.geno1024.ai.mfbpa.ui.theme.BpSurfaceHigh
import com.geno1024.ai.mfbpa.ui.theme.BpText
import com.geno1024.ai.mfbpa.ui.theme.BpTextDim
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private sealed interface MapCameraCmd {
    data class Focus(val nodeId: String) : MapCameraCmd
    data object Overview : MapCameraCmd
    data class ZoomBy(val factor: Float) : MapCameraCmd
}

@Composable
fun WorldMapScreen(
    progress: ProgressData,
    effectiveUnlocked: Set<String>,
    freeSelectActive: Boolean,
    keyboardBridge: KeyboardBridge,
    onSelectCursor: (String) -> Unit,
    onLaunchLevel: (String) -> Unit,
    onBack: () -> Unit,
) {
    var cursorId by remember(progress.cursorNode) {
        val init = if (progress.cursorNode in WorldMap.nodesById) progress.cursorNode else "1-1"
        mutableStateOf(init)
    }
    var camCmd by remember { mutableStateOf<MapCameraCmd?>(null) }
    var camCmdTick by remember { mutableStateOf(0) }

    fun issue(cmd: MapCameraCmd) {
        camCmd = cmd
        camCmdTick++
    }

    fun moveCursorTo(id: String, centerCamera: Boolean = false) {
        if (id !in WorldMap.nodesById) return
        val node = WorldMap.nodesById[id] ?: return
        if (WorldMap.isWarpNode(id) && id !in progress.discoveredWarps && id !in progress.cleared) return
        cursorId = id
        onSelectCursor(id)
        if (centerCamera) issue(MapCameraCmd.Focus(id))
    }

    BackHandler { onBack() }

    DisposableEffect(keyboardBridge, cursorId, effectiveUnlocked, progress.discoveredWarps) {
        keyboardBridge.handler = { keyCode, isDown, repeatCount ->
            val delta: Pair<Int, Int>? = when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> -1 to 0
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 1 to 0
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0 to -1
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0 to 1
                else -> null
            }
            when {
                delta != null -> {
                    if (isDown && repeatCount < 4) {
                        val next = WorldMap.nearestInDirection(
                            cursorId, delta.first, delta.second,
                            effectiveUnlocked, progress.discoveredWarps,
                        )
                        if (next != null) moveCursorTo(next, centerCamera = true)
                    }
                    true
                }
                keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_SPACE || keyCode == KeyEvent.KEYCODE_DPAD_CENTER -> {
                    if (isDown && repeatCount == 0 && cursorId in effectiveUnlocked) {
                        onLaunchLevel(cursorId)
                    }
                    true
                }
                keyCode == KeyEvent.KEYCODE_ESCAPE -> {
                    if (isDown) onBack()
                    true
                }
                else -> false
            }
        }
        onDispose { keyboardBridge.handler = null }
    }

    Row(Modifier.fillMaxSize().background(BpSkyDeep)) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            val density = LocalDensity.current
            val viewW = with(density) { maxWidth.toPx() }
            val viewH = with(density) { maxHeight.toPx() }
            val fitScale = min(viewW / WorldMap.WORLD_WIDTH, viewH / WorldMap.WORLD_HEIGHT) * 0.96f

            var scale by remember { mutableStateOf(0f) }
            var center by remember { mutableStateOf(Offset.Zero) }

            LaunchedEffect(viewW, viewH) {
                if (viewW <= 0f || viewH <= 0f) return@LaunchedEffect
                if (scale <= 0f) {
                    scale = (fitScale * 2.15f).coerceIn(0.6f, 1.1f)
                    val n = WorldMap.nodesById[cursorId]
                    center = Offset(n?.x?.toFloat() ?: 410f, n?.y?.toFloat() ?: 470f)
                }
            }

            LaunchedEffect(camCmdTick) {
                if (scale <= 0f) return@LaunchedEffect
                when (val c = camCmd) {
                    is MapCameraCmd.Focus -> {
                        val n = WorldMap.nodesById[c.nodeId] ?: return@LaunchedEffect
                        center = Offset(n.x.toFloat(), n.y.toFloat())
                    }
                    MapCameraCmd.Overview -> {
                        scale = fitScale
                        center = Offset(WorldMap.WORLD_WIDTH / 2f, WorldMap.WORLD_HEIGHT / 2f)
                    }
                    is MapCameraCmd.ZoomBy -> {
                        scale = (scale * c.factor).coerceIn(fitScale * 0.85f, 2.0f)
                    }
                    null -> Unit
                }
            }

            fun screenPos(n: MapNode): Offset =
                Offset(
                    viewW * 0.5f + (n.x - center.x) * scale,
                    viewH * 0.5f + (n.y - center.y) * scale,
                )

            val isVisible: (MapNode) -> Boolean = { n ->
                !WorldMap.isWarpNode(n.id) || n.id in progress.discoveredWarps || n.id in progress.cleared
            }

            val labelPaint = remember(density) {
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = with(density) { 11.sp.toPx() }
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                    color = android.graphics.Color.WHITE
                    setShadowLayer(3f, 0f, 1f, android.graphics.Color.BLACK)
                }
            }
            val islandPaint = remember(density) {
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = with(density) { 13.sp.toPx() }
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                    color = android.graphics.Color.argb(235, 235, 245, 255)
                    setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
                }
            }

            var animFrame by remember { mutableStateOf(0L) }
            LaunchedEffect(Unit) {
                while (true) {
                    kotlinx.coroutines.delay(60)
                    animFrame++
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(viewW, viewH, fitScale) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(fitScale * 0.85f, 2.0f)
                            center = Offset(center.x - pan.x / scale, center.y - pan.y / scale)
                        }
                    }
                    .pointerInput(viewW, viewH, scale, center) {
                        detectTapGestures { tap ->
                            var best: MapNode? = null
                            var bestDist = Float.MAX_VALUE
                            for (n in WorldMap.nodes) {
                                if (!isVisible(n)) continue
                                val sp = screenPos(n)
                                val d = hypot((sp.x - tap.x).toDouble(), (sp.y - tap.y).toDouble()).toFloat()
                                val hitR = ((22f * scale).coerceIn(12f, 26f)) + 16.dp.toPx()
                                if (d <= hitR && d < bestDist) {
                                    best = n
                                    bestDist = d
                                }
                            }
                            val hit = best
                            if (hit != null) {
                                if (hit.id == cursorId && hit.id in effectiveUnlocked) {
                                    onLaunchLevel(hit.id)
                                } else {
                                    moveCursorTo(hit.id)
                                }
                            }
                        }
                    },
            ) {
                animFrame.let { } // drive pulse
                val tSec = (System.currentTimeMillis() % 2000L) / 2000f
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF0A1A30), Color(0xFF123659))),
                    topLeft = Offset.Zero,
                    size = size,
                )
                if (scale <= 0f) return@Canvas

                // Subtle ocean grid
                val grid = 140f * scale
                if (grid > 24f) {
                    val startX = ((0f - (viewW * 0.5f - center.x * scale)) % grid + grid) % grid
                    val startY = ((0f - (viewH * 0.5f - center.y * scale)) % grid + grid) % grid
                    var gx = startX
                    while (gx < size.width) {
                        drawLine(Color(0x183B78B0), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                        gx += grid
                    }
                    var gy = startY
                    while (gy < size.height) {
                        drawLine(Color(0x183B78B0), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        gy += grid
                    }
                }

                fun toScreen(wx: Float, wy: Float) =
                    Offset(viewW * 0.5f + (wx - center.x) * scale, viewH * 0.5f + (wy - center.y) * scale)

                // Islands
                for (isl in WorldMap.islands) {
                    if (isl.rx <= 0) continue
                    val p = toScreen(isl.cx.toFloat(), isl.cy.toFloat())
                    val rx = isl.rx * scale
                    val ry = isl.ry * scale
                    val fill = when (isl.theme) {
                        Theme.GRASS -> Color(0xFF2C6B41)
                        Theme.ICE -> Color(0xFF2B587F)
                        Theme.SKY -> Color(0xFF497EB3)
                        Theme.LAVA -> Color(0xFF6B2D22)
                        Theme.CASTLE -> Color(0xFF42344F)
                        Theme.SHIP -> Color(0xFF33465C)
                    }
                    val stroke = when (isl.theme) {
                        Theme.GRASS -> Color(0xFF55B874)
                        Theme.ICE -> Color(0xFF69B9E8)
                        Theme.SKY -> Color(0xFF9AD6FF)
                        Theme.LAVA -> Color(0xFFD96543)
                        Theme.CASTLE -> Color(0xFF8B72A6)
                        Theme.SHIP -> Color(0xFF6D8AA8)
                    }
                    drawOval(fill.copy(alpha = 0.55f), topLeft = Offset(p.x - rx, p.y - ry), size = Size(rx * 2, ry * 2))
                    drawOval(stroke.copy(alpha = 0.7f), topLeft = Offset(p.x - rx, p.y - ry), size = Size(rx * 2, ry * 2), style = Stroke(width = 3f))
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(isl.nameZh, p.x, p.y - ry * 0.78f, islandPaint)
                    }
                }

                // Edges
                for (edge in WorldMap.edges) {
                    if (!WorldMap.isEdgeVisible(edge, progress.discoveredWarps)) continue
                    val a = WorldMap.nodesById[edge.from] ?: continue
                    val b = WorldMap.nodesById[edge.to] ?: continue
                    if (!isVisible(a) || !isVisible(b)) continue
                    val pa = screenPos(a)
                    val pb = screenPos(b)
                    val bothCleared = a.id in progress.cleared && b.id in progress.cleared
                    val anyUnlocked = a.id in effectiveUnlocked || b.id in effectiveUnlocked
                    val col = when {
                        edge.secret -> Color(0xFFFFD166)
                        bothCleared -> Color(0xFFFFC83D)
                        a.id in progress.cleared || b.id in progress.cleared -> if (anyUnlocked) Color(0xFF7CE495) else Color(0xFF5588AA)
                        anyUnlocked -> Color(0xFF6FC2FF)
                        else -> Color(0xFF385570)
                    }
                    drawLine(col, pa, pb, strokeWidth = max(2.5f, 6f * scale))
                }

                // Nodes
                val baseNodeR = (21f * scale).coerceIn(12f, 26f)
                for (n in WorldMap.nodes) {
                    if (!isVisible(n)) continue
                    val p = screenPos(n)
                    if (p.x < -60f || p.x > size.width + 60f || p.y < -60f || p.y > size.height + 60f) continue

                    val cleared = n.id in progress.cleared
                    val unlocked = n.id in effectiveUnlocked
                    val isWarp = WorldMap.isWarpNode(n.id)
                    val fill = when {
                        cleared -> Color(0xFFFFC83D)
                        unlocked && isWarp -> Color(0xFF9E7BFF)
                        unlocked -> Color(0xFF4CD137)
                        else -> Color(0xFF314761)
                    }
                    val border = when {
                        n.id == cursorId -> Color(0xFFFFFFFF)
                        unlocked -> Color(0xFFE9F5FF)
                        else -> Color(0xFF587494)
                    }

                    // Boss / branch slightly larger
                    val r = baseNodeR * when (n.kind) {
                        MapNode.Kind.BOSS -> 1.18f
                        MapNode.Kind.BRANCH -> 0.92f
                        MapNode.Kind.WARP -> 1.05f
                        else -> 1f
                    }

                    drawCircle(Color(0xAA08111F), radius = r + 3f, center = p + Offset(0f, 2f))
                    drawCircle(fill, radius = r, center = p)
                    drawCircle(border, radius = r, center = p, style = Stroke(width = if (n.id == cursorId) 4f else 2.5f))

                    if (cleared) {
                        // Star icon for cleared
                        val star = Path()
                        for (i in 0 until 10) {
                            val ang = Math.toRadians((i * 36 - 90).toDouble())
                            val rad = if (i % 2 == 0) r * 0.62f else r * 0.27f
                            val x = (p.x + cos(ang) * rad).toFloat()
                            val y = (p.y + sin(ang) * rad).toFloat()
                            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                        }
                        star.close()
                        drawPath(star, Color(0xFF4A2E00))
                    } else if (!unlocked) {
                        // Lock dot
                        drawRoundRect(
                            Color(0xFF90A8C4),
                            topLeft = Offset(p.x - r * 0.28f, p.y - r * 0.05f),
                            size = Size(r * 0.56f, r * 0.42f),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                    } else if (isWarp) {
                        // Z ship emblem
                        drawCircle(Color(0xFF1D1140), radius = r * 0.36f, center = p)
                    }

                    if (n.kind == MapNode.Kind.BOSS) {
                        // Golden crown above boss node
                        val cw = r * 1.15f
                        val ch = r * 0.55f
                        val top = p.y - r - ch - 3f
                        val crown = Path().apply {
                            moveTo(p.x - cw / 2, top + ch)
                            lineTo(p.x - cw / 2, top + ch * 0.2f)
                            lineTo(p.x - cw * 0.25f, top + ch * 0.55f)
                            lineTo(p.x, top)
                            lineTo(p.x + cw * 0.25f, top + ch * 0.55f)
                            lineTo(p.x + cw / 2, top + ch * 0.2f)
                            lineTo(p.x + cw / 2, top + ch)
                            close()
                        }
                        drawPath(crown, Color(0xFFFFD700))
                        drawPath(crown, Color(0xFF6B4A00), style = Stroke(width = 1.5f))
                    }

                    // Cursor ring + pulsing halo
                    if (n.id == cursorId) {
                        val pulse = (sin(tSec * 2 * Math.PI).toFloat() + 1f) * 0.5f
                        drawCircle(
                            Color(0xFFFFC83D),
                            radius = r + 7f + pulse * 4f,
                            center = p,
                            style = Stroke(width = 3.5f),
                        )
                        // Mario red-hat marker above cursor
                        val my = p.y - r - 16f
                        drawCircle(Color(0xFFE02A24), radius = 7f, center = Offset(p.x, my))
                        drawCircle(Color.White, radius = 3.2f, center = Offset(p.x + 1.5f, my - 1f))
                    }

                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(n.id, p.x, p.y + r + labelPaint.textSize + 4f, labelPaint)
                    }
                }
            }

            // Top-left floating quick legend & buttons
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                color = Color(0xD9142A46),
                shape = RoundedCornerShape(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("世界地图", color = BpGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    MapLegendDot(Color(0xFF4CD137), "可通行")
                    MapLegendDot(Color(0xFFFFC83D), "已通关")
                    MapLegendDot(Color(0xFF314761), "未解锁")
                    MapLegendDot(Color(0xFF9E7BFF), "跳关船")
                }
            }

            // Bottom-left camera controls
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SmallMapButton("全图") { issue(MapCameraCmd.Overview) }
                SmallMapButton("定位") { issue(MapCameraCmd.Focus(cursorId)) }
                SmallMapButton("放大 +") { issue(MapCameraCmd.ZoomBy(1.25f)) }
                SmallMapButton("缩小 -") { issue(MapCameraCmd.ZoomBy(0.8f)) }
            }
        }

        // Right info panel
        val node = WorldMap.nodesById[cursorId]
        val level = Campaign.get(cursorId)
        val isUnlocked = cursorId in effectiveUnlocked
        val isCleared = cursorId in progress.cleared

        Surface(
            modifier = Modifier
                .width(278.dp)
                .fillMaxHeight(),
            color = BpSurface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("关卡详情", color = BpGold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("返回标题")
                    }
                }

                Surface(color = BpSurfaceHigh, shape = RoundedCornerShape(10.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(cursorId, color = BpText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            val tag = when {
                                isCleared -> "已通关 ★" to Color(0xFFFFC83D)
                                WorldMap.isWarpNode(cursorId) && isUnlocked -> "隐藏飞船" to Color(0xFFB99BFF)
                                isUnlocked -> "可挑战" to Color(0xFF6EE86A)
                                else -> "未解锁" to Color(0xFF8FA3BC)
                            }
                            Surface(color = tag.second.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                Text(tag.first, color = tag.second, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        Text(level?.titleZh ?: "未知关卡", color = BpGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("主题：${level?.theme?.labelZh ?: "-"}", color = BpTextDim, fontSize = 12.sp)
                        Text(
                            "最佳金币：${progress.bestCoins[cursorId] ?: 0}/${level?.let { engineCoinCount(it) } ?: 0}",
                            color = BpTextDim,
                            fontSize = 12.sp,
                        )
                        if (level?.boss != null) {
                            Text("Boss 关卡：${UiText.bossLabel(level.boss.type)}", color = Color(0xFFFF8A75), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (level?.warpUnlocks != null) {
                            val dest = level.warpUnlocks
                            val origin = ProgressData.warpOriginFor(level.id)
                            Text(
                                "跳关终点：$dest\n" +
                                    if (origin != null) "抵达后 ${origin} 至 $dest 间沿途关卡变绿可通行，$dest 仍需亲自通关。" else "",
                                color = Color(0xFFB99BFF),
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                            )
                        } else if (!level?.warpTo.isNullOrBlank()) {
                            Text("本关藏有秘密光环通往 ${level.warpTo}（踩上光环可登船或继续本关）。", color = Color(0xFF9FE8C1), fontSize = 11.sp, lineHeight = 16.sp)
                        }
                    }
                }

                Button(
                    onClick = { onLaunchLevel(cursorId) },
                    enabled = isUnlocked,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BpGold,
                        contentColor = Color(0xFF231800),
                        disabledContainerColor = Color(0xFF2C4058),
                        disabledContentColor = Color(0xFF7E93AD),
                    ),
                ) {
                    Text(
                        when {
                            !isUnlocked -> "未解锁（需通关前置关卡）"
                            isCleared -> "再次挑战 $cursorId"
                            WorldMap.isWarpNode(cursorId) -> "登船挑战 $cursorId"
                            else -> "进入关卡 $cursorId"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }

                // Progress summary
                val totalCampaign = 101
                val clearedCampaignCount = progress.cleared.count { WorldMap.nodesById[it] != null }
                val grantedCount = progress.warpGranted.count { it !in progress.cleared && it in WorldMap.nodesById }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("总进度：已通关 $clearedCampaignCount / $totalCampaign", color = BpText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("跳关变绿可通行：$grantedCount 关 · 已发现跳关船：${progress.discoveredWarps.size}/3", color = BpTextDim, fontSize = 12.sp)
                    if (freeSelectActive) {
                        Text("自由选关已开启：所有非隐藏关卡均可直接挑战。", color = BpGrass, fontSize = 11.sp)
                    }
                }

                Text(
                    "操作：拖动平移、双指缩放；点击节点选中，再点一次进入。\n键盘方向键 / WASD 移动光标，回车/空格进入。",
                    color = BpTextDim,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

private fun engineCoinCount(level: com.geno1024.ai.mfbpa.game.LevelData): Int =
    level.normalizedRows().sumOf { row -> row.count { it == '*' } }

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
        Text(label, color = BpText, fontSize = 11.sp)
    }
}

@Composable
private fun SmallMapButton(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color(0xE6224470),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(text, color = BpText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
    }
}
