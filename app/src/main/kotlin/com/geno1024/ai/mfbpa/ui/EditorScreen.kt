package com.geno1024.ai.mfbpa.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geno1024.ai.mfbpa.data.CustomLevelStore
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Theme
import com.geno1024.ai.mfbpa.ui.theme.BpGold
import com.geno1024.ai.mfbpa.ui.theme.BpGrass
import com.geno1024.ai.mfbpa.ui.theme.BpIce
import com.geno1024.ai.mfbpa.ui.theme.BpSkyDeep
import com.geno1024.ai.mfbpa.ui.theme.BpSurface
import com.geno1024.ai.mfbpa.ui.theme.BpSurfaceHigh
import com.geno1024.ai.mfbpa.ui.theme.BpText
import com.geno1024.ai.mfbpa.ui.theme.BpTextDim
import kotlin.math.floor
import kotlin.math.min

private enum class EditorMode { PAINT, BOSS, SIGN }

@Composable
fun EditorScreen(
    initialDraft: LevelData,
    originalStoredId: String?,
    store: CustomLevelStore,
    keyboardBridge: KeyboardBridge,
    onDraftPersisted: (LevelData) -> Unit,
    onPlaytest: (LevelData) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    var draft by remember { mutableStateOf(initialDraft) }
    var mode by remember { mutableStateOf(EditorMode.PAINT) }
    var selectedChar by remember { mutableStateOf('W') }
    var signDialogCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var toastIsError by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    fun showMsg(msg: String, isError: Boolean = false) {
        toastMsg = msg
        toastIsError = isError
    }

    androidx.compose.runtime.LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            kotlinx.coroutines.delay(3000)
            toastMsg = null
        }
    }

    val errors = draft.validate()
    val warnings = buildList {
        if (!draft.warpTo.isNullOrBlank() && draft.normalizedRows().none { 'O' in it }) {
            add("已设置 warpTo，但网格中没有 O 光环，玩家踩不到出口将无法触发跳关")
        }
        if (draft.warpUnlocks != null && draft.timeLimitSec <= 0) {
            add("跳关船关卡需要设置 timeLimitSec 限时（>0 秒）")
        }
    }

    fun saveToLibrary(): Boolean {
        val errs = draft.validate()
        if (errs.isNotEmpty()) {
            showMsg("无法保存：请先修正校验错误（${errs.first()}）", isError = true)
            return false
        }
        return try {
            if (originalStoredId != null &&
                CustomLevelStore.sanitizeId(originalStoredId) != CustomLevelStore.sanitizeId(draft.id)
            ) {
                // Renamed id: remove the previous file after writing the new one.
                store.delete(initialDraft.copy(id = originalStoredId))
            }
            store.save(draft)
            onDraftPersisted(draft)
            showMsg("已保存到自制关卡库：${draft.id}")
            true
        } catch (e: Exception) {
            showMsg("保存失败：${e.message ?: "未知错误"}", isError = true)
            false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(draft.toJsonString().toByteArray(Charsets.UTF_8))
                } ?: throw IllegalArgumentException("无法写入文件")
                showMsg("已导出 ${draft.id}.json")
            } catch (e: Exception) {
                showMsg("导出失败：${e.message ?: "写入异常"}，可改用「复制 JSON」", isError = true)
            }
        }
    }

    fun handleExit() {
        if (errors.isNotEmpty() || draft != initialDraft) confirmExit = true else onBack()
    }

    BackHandler { handleExit() }
    DisposableEffect(keyboardBridge) {
        keyboardBridge.handler = { keyCode, isDown, _ ->
            if (isDown && keyCode == KeyEvent.KEYCODE_ESCAPE) {
                handleExit()
                true
            } else false
        }
        onDispose { keyboardBridge.handler = null }
    }

    Box(Modifier.fillMaxSize().background(BpSkyDeep)) {
        Column(Modifier.fillMaxSize()) {
            // Top toolbar
            Surface(color = BpSurface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("关卡编辑器", color = BpGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.width(4.dp))
                    ModeChip("绘制", mode == EditorMode.PAINT) { mode = EditorMode.PAINT }
                    ModeChip("Boss", mode == EditorMode.BOSS) { mode = EditorMode.BOSS }
                    ModeChip("告示牌", mode == EditorMode.SIGN) { mode = EditorMode.SIGN }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onPlaytest(draft) },
                        enabled = errors.isEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BpGrass,
                            contentColor = Color(0xFF072000),
                            disabledContainerColor = Color(0xFF274638),
                            disabledContentColor = Color(0xFF6F9681),
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                    ) { Text("▶ 试玩", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { saveToLibrary() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) { Text("保存", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            val copy = draft.copy(id = store.uniqueId(draft.id.take(20)))
                            if (copy.validate().isEmpty()) {
                                try {
                                    store.save(copy)
                                    draft = copy
                                    onDraftPersisted(copy)
                                    showMsg("已另存为新副本：${copy.id}")
                                } catch (e: Exception) {
                                    showMsg("另存失败：${e.message}", isError = true)
                                }
                            } else {
                                showMsg("另存失败：${copy.validate().first()}", isError = true)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) { Text("另存副本", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { exportLauncher.launch("${CustomLevelStore.sanitizeId(draft.id)}.json") },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) { Text("导出 JSON", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            ClipboardUtil.copy(context, "Level JSON", draft.toJsonString())
                            showMsg("已复制关卡 JSON 到剪贴板")
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) { Text("复制 JSON", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { handleExit() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) { Text("返回", fontSize = 12.sp) }
                }
            }

            Row(Modifier.fillMaxSize()) {
                // Left: palette + canvas
                Column(
                    modifier = Modifier.weight(1.7f).fillMaxHeight().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when (mode) {
                        EditorMode.PAINT -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                for (entry in UiText.legendEntries) {
                                    val sel = selectedChar == entry.char
                                    Surface(
                                        color = Color(entry.colorRgb).copy(alpha = if (sel) 1f else 0.72f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .border(
                                                width = if (sel) 2.5.dp else 1.dp,
                                                color = if (sel) BpGold else Color(0x44FFFFFF),
                                                shape = RoundedCornerShape(6.dp),
                                            )
                                            .clickable { selectedChar = entry.char },
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                if (entry.char == '.') "⌫" else entry.char.toString(),
                                                color = paletteTextColor(entry.colorRgb),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                entry.shortLabel,
                                                color = paletteTextColor(entry.colorRgb),
                                                fontSize = 9.sp,
                                            )
                                        }
                                    }
                                }
                            }
                            val info = UiText.legendFor(selectedChar)
                            Text(
                                "当前画笔 [${info.char}] ${info.shortLabel}：${info.description}",
                                color = BpIce,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                        EditorMode.BOSS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("点击画布放置/移动 Boss（占 2×2 格）", color = BpText, fontSize = 11.sp)
                                Spacer(Modifier.weight(1f))
                                ModeChip("卡美克 KAMEK", draft.boss?.type != "BOWSER") {
                                    draft = EditorTemplates.setBossAt(draft, draft.boss?.x ?: (draft.gridWidth / 2 - 1), draft.boss?.y ?: 2, "KAMEK")
                                }
                                ModeChip("酷霸王 BOWSER", draft.boss?.type == "BOWSER") {
                                    draft = EditorTemplates.setBossAt(draft, draft.boss?.x ?: (draft.gridWidth / 2 - 1), draft.boss?.y ?: 2, "BOWSER")
                                }
                                if (draft.boss != null) {
                                    OutlinedButton(
                                        onClick = { draft = draft.copy(boss = null) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    ) { Text("移除 Boss", fontSize = 11.sp, color = Color(0xFFFF9E8F)) }
                                }
                            }
                            val b = draft.boss
                            if (b != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("位置 (${b.x}, ${b.y})", color = BpTextDim, fontSize = 11.sp)
                                    StepperInline("HP", b.hp, 1, 20, 1) { v -> draft = draft.copy(boss = b.copy(hp = v)) }
                                    StepperInline("攻击周期(帧)", b.periodTicks, 60, 900, 30) { v -> draft = draft.copy(boss = b.copy(periodTicks = v)) }
                                    Text("(约 ${"%.1f".format(b.periodTicks / 60.0)} 秒/次)", color = BpTextDim, fontSize = 10.sp)
                                }
                            } else {
                                Text("尚未放置 Boss。放置 Boss 后，本关目标变为击败 Boss（也可用光环跳关）。", color = BpTextDim, fontSize = 11.sp)
                            }
                        }
                        EditorMode.SIGN -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "点击任意格子添加/编辑告示牌文字，玩家走近牌子会自动弹出提示（当前 ${draft.signs.size} 块牌子）",
                                    color = BpText,
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(
                                "提示：牌子作为悬浮标记叠在格子上，不会改变地形本身；重复点击同一格可修改或删除。",
                                color = BpTextDim,
                                fontSize = 10.sp,
                            )
                        }
                    }

                    // Grid Canvas
                    val cols = draft.gridWidth
                    val rowsCount = draft.gridHeight
                    val cellPaint = remember(LocalDensity.current) {
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            typeface = Typeface.DEFAULT_BOLD
                            textAlign = Paint.Align.CENTER
                        }
                    }
                    val latestDraft by rememberUpdatedState(draft)
                    val latestOnChange by rememberUpdatedState<(LevelData) -> Unit> { draft = it }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFF0A1524), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0x334C7AB8), RoundedCornerShape(8.dp)),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(mode, selectedChar, cols, rowsCount) {
                                    if (mode != EditorMode.PAINT) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var activeId = down.id
                                        var lastCell: Pair<Int, Int>? = null
                                        while (true) {
                                            val ch = currentEvent.changes.firstOrNull { it.id == activeId && it.pressed }
                                                ?: currentEvent.changes.firstOrNull { it.pressed }
                                            if (ch == null) break
                                            activeId = ch.id
                                            val cell = cellFromOffset(ch.position, size.width.toFloat(), size.height.toFloat(), cols, rowsCount)
                                            if (cell != null && cell != lastCell) {
                                                latestOnChange(EditorTemplates.paintCell(latestDraft, cell.first, cell.second, selectedChar))
                                                lastCell = cell
                                            }
                                            ch.consume()
                                            val ev = awaitPointerEvent()
                                            if (ev.changes.none { it.pressed }) break
                                        }
                                    }
                                }
                                .pointerInput(mode, draft.boss, cols, rowsCount) {
                                    if (mode == EditorMode.PAINT) return@pointerInput
                                    detectTapGestures { tap ->
                                        val cell = cellFromOffset(tap, size.width.toFloat(), size.height.toFloat(), cols, rowsCount) ?: return@detectTapGestures
                                        when (mode) {
                                            EditorMode.BOSS -> {
                                                draft = EditorTemplates.setBossAt(draft, cell.first, cell.second)
                                            }
                                            EditorMode.SIGN -> {
                                                signDialogCell = cell
                                            }
                                            EditorMode.PAINT -> Unit
                                        }
                                    }
                                },
                        ) {
                            val cellPx = min(size.width / cols, size.height / rowsCount)
                            val originX = (size.width - cellPx * cols) / 2f
                            val originY = (size.height - cellPx * rowsCount) / 2f
                            val norm = draft.normalizedRows()

                            drawRect(
                                Color(0xFF122236),
                                topLeft = Offset(originX, originY),
                                size = Size(cellPx * cols, cellPx * rowsCount),
                            )

                            for (y in 0 until rowsCount) {
                                for (x in 0 until cols) {
                                    val ch = norm[y][x]
                                    val left = originX + x * cellPx
                                    val top = originY + y * cellPx
                                    val col = Color(UiText.legendFor(ch).colorRgb)
                                    if (ch != '.') {
                                        drawRoundRect(
                                            color = col.copy(alpha = 0.88f),
                                            topLeft = Offset(left + 1.5f, top + 1.5f),
                                            size = Size(cellPx - 3f, cellPx - 3f),
                                            cornerRadius = CornerRadius(3f, 3f),
                                        )
                                    }
                                    // Subtle grid line
                                    drawRect(
                                        color = Color(0x1E5D84B0),
                                        topLeft = Offset(left, top),
                                        size = Size(cellPx, cellPx),
                                        style = Stroke(width = 1f),
                                    )
                                    if (ch != '.' && ch != '#' && ch != '=' && ch != 'H') {
                                        cellPaint.textSize = cellPx * 0.52f
                                        cellPaint.color = if (ch in "WB*") android.graphics.Color.BLACK else paletteTextColorArgb(ch)
                                        drawIntoCanvas { c ->
                                            c.nativeCanvas.drawText(ch.toString(), left + cellPx / 2f, top + cellPx * 0.68f, cellPaint)
                                        }
                                    }
                                }
                            }

                            // Boss footprint overlay
                            draft.boss?.let { b ->
                                val left = originX + b.x * cellPx
                                val top = originY + b.y * cellPx
                                drawRect(
                                    color = Color(0x77D81B60),
                                    topLeft = Offset(left, top),
                                    size = Size(cellPx * 2, cellPx * 2),
                                )
                                drawRect(
                                    color = Color(0xFFFFD54F),
                                    topLeft = Offset(left, top),
                                    size = Size(cellPx * 2, cellPx * 2),
                                    style = Stroke(width = 3f),
                                )
                                cellPaint.textSize = cellPx * 0.5f
                                cellPaint.color = android.graphics.Color.WHITE
                                drawIntoCanvas { c ->
                                    c.nativeCanvas.drawText(
                                        if (b.type == "BOWSER") "酷霸" else "卡美",
                                        left + cellPx,
                                        top + cellPx * 0.7f,
                                        cellPaint,
                                    )
                                    c.nativeCanvas.drawText(
                                        "HP ${b.hp}",
                                        left + cellPx,
                                        top + cellPx * 1.35f,
                                        cellPaint,
                                    )
                                }
                            }

                            // Sign overlays
                            for (sg in draft.signs) {
                                if (sg.x !in 0 until cols || sg.y !in 0 until rowsCount) continue
                                val left = originX + sg.x * cellPx
                                val top = originY + sg.y * cellPx
                                val r = cellPx * 0.24f
                                drawCircle(Color(0xFFFFD54F), radius = r, center = Offset(left + cellPx - r - 1f, top + r + 1f))
                            }

                            // Highlight ring for boss placement / selected char P
                            if (mode == EditorMode.BOSS && draft.boss != null) {
                                // Already outlined above
                            }
                        }

                        // Coordinate hint bottom-right inside canvas
                        Text(
                            "${cols}×${rowsCount} 格",
                            color = BpTextDim,
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                        )
                    }
                }

                // Right: metadata panel
                Surface(
                    color = BpSurface,
                    modifier = Modifier.width(292.dp).fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("关卡参数", color = BpGold, fontSize = 15.sp, fontWeight = FontWeight.Bold)

                        EditorTextField("关卡 ID（字母/数字/-/_，1~24 位）", draft.id) { raw ->
                            val clean = raw.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }.take(24)
                            draft = draft.copy(id = clean)
                        }
                        EditorTextField("中文标题", draft.titleZh) { v ->
                            draft = draft.copy(titleZh = v, title = if (draft.title == draft.titleZh || draft.title.isBlank()) v else draft.title)
                        }
                        EditorTextField("英文标题（内部标识用）", draft.title) { v ->
                            draft = draft.copy(title = v)
                        }

                        Text("关卡主题", color = BpText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        val themes = Theme.entries
                        themes.chunked(3).forEach { rowThemes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                rowThemes.forEach { t ->
                                    ModeChip(t.labelZh, draft.theme == t, Modifier.weight(1f)) {
                                        draft = draft.copy(theme = t)
                                    }
                                }
                            }
                        }

                        Text("尺寸与补给", color = BpText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        StepperRow("网格宽度", draft.gridWidth, 8, 40, 1) { w -> draft = EditorTemplates.resizeGrid(draft, w, draft.gridHeight) }
                        StepperRow("网格高度", draft.gridHeight, 6, 20, 1) { h -> draft = EditorTemplates.resizeGrid(draft, draft.gridWidth, h) }
                        StepperRow("初始炸弹", draft.bombs, 0, 99, 1) { v -> draft = draft.copy(bombs = v) }
                        StepperRow("初始梯子", draft.ladders, 0, 99, 1) { v -> draft = draft.copy(ladders = v) }
                        StepperRow("初始砖块", draft.bricks, 0, 99, 1) { v -> draft = draft.copy(bricks = v) }
                        StepperRow("通关所需金币", draft.requiredCoins, 0, 99, 1) { v -> draft = draft.copy(requiredCoins = v) }
                        StepperRow("加农炮周期(帧)", draft.cannonPeriodTicks, 40, 600, 10) { v -> draft = draft.copy(cannonPeriodTicks = v) }
                        StepperRow("限时(秒,0=不限)", draft.timeLimitSec, 0, 600, 5) { v -> draft = draft.copy(timeLimitSec = v) }

                        EditorSwitchRow("禁止炸毁目标木砖 W", "炸到 W 会直接判失败，必须推动解决", draft.noBombTargets) { v ->
                            draft = draft.copy(noBombTargets = v)
                        }
                        EditorSwitchRow("铁门初始开启", "关闭则铁门默认挡住去路，需开关切换", draft.gatesOpen) { v ->
                            draft = draft.copy(gatesOpen = v)
                        }

                        Text("隐藏光环 / 跳关船", color = BpText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("warpTo：踩上 O 光环后传送到的关卡 ID（普通光环填目标关；隐藏跳关船入口填 Z-1 / Z-2 / Z-3）。", color = BpTextDim, fontSize = 10.sp, lineHeight = 14.sp)
                        EditorTextField("warpTo（留空表示无光环跳关）", draft.warpTo.orEmpty()) { v ->
                            draft = draft.copy(warpTo = v.trim().ifEmpty { null })
                        }
                        Text("warpUnlocks：仅跳关船专用！填抵达后解锁的目的地 ID（如 1-20、3-1、3-15）。沿途变绿可通行，目的地仍需亲自通关。", color = BpTextDim, fontSize = 10.sp, lineHeight = 14.sp)
                        EditorTextField("warpUnlocks（普通关卡留空）", draft.warpUnlocks.orEmpty()) { v ->
                            draft = draft.copy(warpUnlocks = v.trim().ifEmpty { null })
                        }

                        Text("关卡提示（每行一条，靠近玩家开局或点「提示」时显示）", color = BpText, fontSize = 11.sp)
                        var hintsInput by remember(initialDraft.id) { mutableStateOf(draft.hints.joinToString("\n")) }
                        OutlinedTextField(
                            value = hintsInput,
                            onValueChange = { v ->
                                hintsInput = v
                                draft = draft.copy(hints = v.split('\n').map { it.trim() }.filter { it.isNotEmpty() })
                            },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = TextStyle(color = BpText, fontSize = 12.sp),
                        )

                        // Live validation
                        Surface(
                            color = if (errors.isEmpty()) BpGrass.copy(alpha = 0.14f) else Color(0x33E05A47),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    if (errors.isEmpty()) "✔ 校验通过，可试玩、保存与导出" else "✘ 存在 ${errors.size} 项校验错误（修正后才能试玩/保存）",
                                    color = if (errors.isEmpty()) BpGrass else Color(0xFFFF9E8F),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                errors.forEach { e ->
                                    Text("• $e", color = BpText, fontSize = 11.sp, lineHeight = 15.sp)
                                }
                                warnings.forEach { w ->
                                    Text("提示：$w", color = BpGold, fontSize = 10.sp, lineHeight = 14.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        // Toast banner
        if (toastMsg != null) {
            Surface(
                color = if (toastIsError) Color(0xEE5C1E1E) else Color(0xEE18482B),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .widthIn(max = 620.dp),
            ) {
                Text(
                    toastMsg!!,
                    color = BpText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }

        // Sign edit dialog
        signDialogCell?.let { (sx, sy) ->
            val existing = draft.signs.firstOrNull { it.x == sx && it.y == sy }
            var text by remember(sx, sy) { mutableStateOf(existing?.textZh ?: "") }
            EditorModal {
                Text("告示牌 ($sx, $sy)", color = BpGold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("玩家走到牌子相邻格时会自动显示这段文字。", color = BpTextDim, fontSize = 12.sp)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = BpText, fontSize = 13.sp),
                    label = { Text("牌子内容", fontSize = 11.sp) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { signDialogCell = null }, modifier = Modifier.weight(1f)) { Text("取消", fontSize = 12.sp) }
                    if (existing != null) {
                        OutlinedButton(
                            onClick = {
                                draft = EditorTemplates.removeSign(draft, sx, sy)
                                signDialogCell = null
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("删除牌子", fontSize = 12.sp, color = Color(0xFFFF9E8F)) }
                    }
                    Button(
                        onClick = {
                            draft = EditorTemplates.upsertSign(draft, sx, sy, text)
                            signDialogCell = null
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                    ) { Text("保存", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Unsaved changes confirmation
        if (confirmExit) {
            EditorModal {
                Text("退出编辑器？", color = BpGold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("当前草稿尚未保存到自制关卡库（或包含未保存修改），直接退出将丢失本次编辑。", color = BpText, fontSize = 13.sp, lineHeight = 19.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { confirmExit = false }, modifier = Modifier.weight(1f)) { Text("继续编辑") }
                    OutlinedButton(
                        onClick = {
                            confirmExit = false
                            onBack()
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("不保存退出", color = Color(0xFFFF9E8F)) }
                    Button(
                        onClick = {
                            if (saveToLibrary()) {
                                confirmExit = false
                                onBack()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                    ) { Text("保存并退出", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

private fun cellFromOffset(pos: Offset, viewW: Float, viewH: Float, cols: Int, rows: Int): Pair<Int, Int>? {
    if (viewW <= 0f || viewH <= 0f || cols <= 0 || rows <= 0) return null
    val cellPx = min(viewW / cols, viewH / rows)
    val originX = (viewW - cellPx * cols) / 2f
    val originY = (viewH - cellPx * rows) / 2f
    val gx = floor((pos.x - originX) / cellPx).toInt()
    val gy = floor((pos.y - originY) / cellPx).toInt()
    return if (gx in 0 until cols && gy in 0 until rows) gx to gy else null
}

private fun paletteTextColor(rgb: Int): Color {
    val r = (rgb shr 16) and 0xFF
    val g = (rgb shr 8) and 0xFF
    val b = rgb and 0xFF
    val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    return if (lum > 0.62) Color(0xFF101820) else Color(0xFFF4F7FB)
}

private fun paletteTextColorArgb(ch: Char): Int =
    when (ch) {
        'W', 'B', '*', '=', 'H', 'k' -> android.graphics.Color.BLACK
        else -> android.graphics.Color.WHITE
    }

@Composable
private fun ModeChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(if (selected) BpGold.copy(alpha = 0.25f) else BpSurfaceHigh, RoundedCornerShape(7.dp))
            .border(1.3.dp, if (selected) BpGold else Color(0xFF335173), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) BpGold else BpText, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun EditorTextField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label, fontSize = 10.sp) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        textStyle = TextStyle(color = BpText, fontSize = 12.sp),
    )
}

@Composable
private fun EditorSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, color = BpText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = BpTextDim, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StepperRow(label: String, value: Int, minVal: Int, maxVal: Int, step: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = BpText, fontSize = 12.sp, modifier = Modifier.weight(1f))
        StepperButtons(value, minVal, maxVal, step, onChange)
    }
}

@Composable
private fun StepperInline(label: String, value: Int, minVal: Int, maxVal: Int, step: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = BpText, fontSize = 11.sp, modifier = Modifier.padding(end = 4.dp))
        StepperButtons(value, minVal, maxVal, step, onChange)
    }
}

@Composable
private fun StepperButtons(value: Int, minVal: Int, maxVal: Int, step: Int, onChange: (Int) -> Unit) {
    Surface(color = BpSurfaceHigh, shape = RoundedCornerShape(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "－",
                color = if (value > minVal) BpGold else BpTextDim,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(enabled = value > minVal) { onChange((value - step).coerceAtLeast(minVal)) }.padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Text(
                value.toString(),
                color = BpText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.widthIn(min = 30.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                "＋",
                color = if (value < maxVal) BpGold else BpTextDim,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(enabled = value < maxVal) { onChange((value + step).coerceAtMost(maxVal)) }.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun EditorModal(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB0000000)).clickable(enabled = false, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Surface(color = BpSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(16.dp).width(480.dp)) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { content() }
        }
    }
}
