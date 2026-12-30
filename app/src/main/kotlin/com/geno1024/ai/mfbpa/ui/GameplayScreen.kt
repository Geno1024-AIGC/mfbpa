package com.geno1024.ai.mfbpa.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.geno1024.ai.mfbpa.data.GameSettings
import com.geno1024.ai.mfbpa.data.ProgressRepository
import com.geno1024.ai.mfbpa.game.GameEngine
import com.geno1024.ai.mfbpa.game.GameEvent
import com.geno1024.ai.mfbpa.game.InputController
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.PadDir
import com.geno1024.ai.mfbpa.game.ProgressData
import com.geno1024.ai.mfbpa.game.Status
import com.geno1024.ai.mfbpa.game.WorldMap
import com.geno1024.ai.mfbpa.game.audio.SoundEngine
import com.geno1024.ai.mfbpa.game.render.GameView
import com.geno1024.ai.mfbpa.ui.theme.BpGold
import com.geno1024.ai.mfbpa.ui.theme.BpGrass
import com.geno1024.ai.mfbpa.ui.theme.BpIce
import com.geno1024.ai.mfbpa.ui.theme.BpSkyDeep
import com.geno1024.ai.mfbpa.ui.theme.BpSurface
import com.geno1024.ai.mfbpa.ui.theme.BpText
import com.geno1024.ai.mfbpa.ui.theme.BpTextDim
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.atan2

@Composable
fun GameplayScreen(
    level: LevelData,
    isCampaign: Boolean,
    playtestFromEditor: Boolean,
    settings: GameSettings,
    progress: ProgressData,
    progressRepo: ProgressRepository,
    soundEngine: SoundEngine,
    keyboardBridge: KeyboardBridge,
    overrideDir: File?,
    onSettingsChanged: (GameSettings) -> Unit,
    onProgressChanged: (ProgressData) -> Unit,
    onLaunchCampaign: (String) -> Unit,
    onLeaveToMap: () -> Unit,
    onLeaveToLibrary: () -> Unit,
    onBackToEditor: () -> Unit,
) {
    var engine by remember(level) { mutableStateOf(GameEngine(level)) }
    val inputController = remember { InputController() }

    var paused by remember(engine) { mutableStateOf(false) }
    var uiStatus by remember(engine) { mutableStateOf(engine.status) }
    var lastWin by remember(engine) { mutableStateOf<GameEvent.Win?>(null) }
    var winRecorded by remember(engine) { mutableStateOf(false) }
    var warpHandled by remember(engine) { mutableStateOf(false) }
    var showHints by remember(engine) { mutableStateOf(false) }
    var showExitConfirm by remember(engine) { mutableStateOf(false) }
    var hudTick by remember(engine) { mutableStateOf(0) }

    val effectiveUnlocked = ProgressRepository.effectiveUnlocked(progress, settings.freeSelectUnlocked)

    fun restartLevel() {
        inputController.clearAll()
        engine = GameEngine(level)
        uiStatus = Status.PLAYING
        paused = false
        lastWin = null
        winRecorded = false
        warpHandled = false
        showExitConfirm = false
        soundEngine.resumeMusic()
        soundEngine.onThemeChanged(level.theme)
    }

    fun exitDestination() {
        inputController.clearAll()
        when {
            playtestFromEditor -> onBackToEditor()
            isCampaign -> onLeaveToMap()
            else -> onLeaveToLibrary()
        }
    }

    // Auto-pause gameplay when app goes to background.
    val pauseLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(pauseLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                paused = true
                inputController.clearAll()
            }
        }
        pauseLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { pauseLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(paused, showExitConfirm) {
        val isPaused = paused || showExitConfirm
        if (isPaused) inputController.clearAll()
        soundEngine.setGamePaused(isPaused)
    }

    LaunchedEffect(settings.musicEnabled, settings.sfxEnabled, settings.assetPackEnabled, overrideDir) {
        soundEngine.musicEnabled = settings.musicEnabled
        soundEngine.sfxEnabled = settings.sfxEnabled
        soundEngine.setOverrideDir(if (settings.assetPackEnabled) overrideDir else null)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) soundEngine.onHostResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(level) {
        soundEngine.musicEnabled = settings.musicEnabled
        soundEngine.sfxEnabled = settings.sfxEnabled
        soundEngine.setOverrideDir(if (settings.assetPackEnabled) overrideDir else null)
        soundEngine.setGamePaused(false)
        soundEngine.onThemeChanged(level.theme)
        onDispose {
            inputController.clearAll()
            soundEngine.stopMusic()
            soundEngine.setGamePaused(false)
        }
    }

    // Refresh HUD counters / active sign / timer periodically while running.
    LaunchedEffect(engine, paused, uiStatus) {
        while (!paused && uiStatus == Status.PLAYING) {
            delay(120)
            hudTick++
        }
    }

    // Record clear / discover warps once when end-states are reached.
    LaunchedEffect(engine, uiStatus) {
        when (uiStatus) {
            Status.WON -> {
                if (!winRecorded) {
                    winRecorded = true
                    if (isCampaign) {
                        onProgressChanged(progressRepo.mutate { it.recordClear(level, engine.coinsCollected) })
                    }
                }
            }
            Status.WARPED -> {
                if (!warpHandled) {
                    warpHandled = true
                    if (level.warpUnlocks != null) {
                        if (isCampaign) {
                            onProgressChanged(progressRepo.mutate { it.recordClear(level, engine.coinsCollected) })
                        }
                    } else {
                        val target = engine.warpTargetId
                        if (!target.isNullOrBlank()) {
                            onProgressChanged(progressRepo.mutate { it.discoverWarp(target) })
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    // Physical keyboard / D-pad handling.
    DisposableEffect(keyboardBridge, engine, paused, uiStatus, settings, progress) {
        keyboardBridge.handler = { keyCode, isDown, repeatCount ->
            val dir = when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> PadDir.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> PadDir.RIGHT
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> PadDir.UP
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> PadDir.DOWN
                else -> null
            }
            if (dir != null) {
                inputController.setKeyDirection(dir, isDown && uiStatus == Status.PLAYING && !paused)
                true
            } else when (keyCode) {
                KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_ESCAPE -> {
                    if (isDown && repeatCount == 0 && uiStatus == Status.PLAYING && !showExitConfirm) {
                        paused = !paused
                    }
                    true
                }
                KeyEvent.KEYCODE_R -> {
                    if (isDown && repeatCount == 0 && !showExitConfirm) restartLevel()
                    true
                }
                KeyEvent.KEYCODE_SPACE -> {
                    if (uiStatus == Status.PLAYING && !paused) {
                        if (isDown && repeatCount == 0) inputController.triggerBomb()
                        true
                    } else false
                }
                KeyEvent.KEYCODE_L -> {
                    if (uiStatus == Status.PLAYING && !paused) {
                        if (isDown && repeatCount == 0) inputController.triggerLadder()
                        true
                    } else false
                }
                KeyEvent.KEYCODE_B, KeyEvent.KEYCODE_K -> {
                    if (uiStatus == Status.PLAYING && !paused) {
                        if (isDown && repeatCount == 0) inputController.triggerBrick()
                        true
                    } else false
                }
                else -> false
            }
        }
        onDispose { keyboardBridge.handler = null }
    }

    BackHandler {
        if (showExitConfirm) showExitConfirm = false
        else if (uiStatus == Status.PLAYING) paused = !paused
        else exitDestination()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070D18)),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> GameView(ctx) },
            update = { gv ->
                gv.engine = engine
                gv.paused = paused || showExitConfirm || uiStatus != Status.PLAYING
                gv.showPreviews = settings.showPreviews
                gv.inputSource = { inputController.nextFrameInput() }
                gv.previewInputDown = { inputController.downHeld }
                gv.setAssetOverrideDir(if (settings.assetPackEnabled) overrideDir else null)
                gv.onEvents = { events ->
                    soundEngine.handleEvents(events)
                    for (e in events) {
                        if (e is GameEvent.Win) lastWin = e
                    }
                    uiStatus = engine.status
                    hudTick++
                }
            },
        )

        // Reference hudTick so HUD values recompose on tick refresh.
        val hudSnapshot = run {
            hudTick
            HudSnapshot(
                remainingTargets = engine.remainingTargets,
                targetTotal = engine.targetTotal,
                coins = engine.coinsCollected,
                coinsTotal = engine.coinsTotal,
                bombsLeft = engine.bombsLeft,
                laddersLeft = engine.laddersLeft,
                bricksLeft = engine.bricksLeft,
                remainingTimeSec = engine.remainingTimeSec,
                bossHp = engine.bossHp,
                bossMaxHp = level.boss?.hp ?: 0,
                signText = if (uiStatus == Status.PLAYING) engine.activeSign()?.textZh else null,
            )
        }

        // Top HUD bar
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            color = Color(0xD9142A46),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.widthIn(max = 165.dp)) {
                    Text(
                        text = "${level.id} · ${level.titleZh}",
                        color = BpText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = level.theme.labelZh + (if (playtestFromEditor) " · 试玩" else ""),
                        color = BpTextDim,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
                HudPill(text = "目标 ${hudSnapshot.remainingTargets}/${hudSnapshot.targetTotal}", color = Color(0xFFFFA94D))
                if (level.boss != null) {
                    HudPill(
                        text = "${UiText.bossLabel(level.boss.type)} HP ${hudSnapshot.bossHp}/${hudSnapshot.bossMaxHp}",
                        color = BpIce,
                    )
                }
                HudPill(
                    text = if (level.requiredCoins > 0) "金币 ${hudSnapshot.coins}/${level.requiredCoins}"
                    else "金币 ${hudSnapshot.coins}/${hudSnapshot.coinsTotal}",
                    color = BpGold,
                )
                HudPill(text = "弹 ${hudSnapshot.bombsLeft} · 梯 ${hudSnapshot.laddersLeft} · 砖 ${hudSnapshot.bricksLeft}", color = BpGrass)
                if (level.timeLimitSec > 0) {
                    HudPill(
                        text = "限时 ${hudSnapshot.remainingTimeSec}s",
                        color = if (hudSnapshot.remainingTimeSec <= 10) Color(0xFFFF6B6B) else BpText,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (level.hints.isNotEmpty()) {
                    SmallHudButton(text = "提示", onClick = { showHints = !showHints })
                }
                SmallHudButton(text = "重开", onClick = { restartLevel() })
                SmallHudButton(text = if (paused) "继续" else "暂停", onClick = {
                    if (uiStatus == Status.PLAYING) paused = !paused
                })
                SmallHudButton(text = "退出", onClick = { showExitConfirm = true })
            }
        }

        // Hint card (non-modal, below HUD)
        if (showHints && level.hints.isNotEmpty() && uiStatus == Status.PLAYING) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp)
                    .widthIn(max = 620.dp),
                color = Color(0xEE1D3B61),
                shape = RoundedCornerShape(10.dp),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("关卡提示", color = BpGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "关闭",
                            color = BpIce,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable { showHints = false }.padding(4.dp),
                        )
                    }
                    level.hints.forEach { h ->
                        Text("• $h", color = BpText, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }

        // Active sign bubble near bottom-center
        if (hudSnapshot.signText != null && !paused && uiStatus == Status.PLAYING) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .widthIn(max = 340.dp),
                color = Color(0xE62A2416),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = hudSnapshot.signText,
                    color = Color(0xFFFFE2A8),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Virtual multi-touch D-pad
        VirtualDPad(
            enabled = uiStatus == Status.PLAYING && !paused && !showExitConfirm,
            inputController = inputController,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 12.dp),
        )

        // Three tool buttons bottom-right
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ToolButton(
                label = "炸弹",
                count = hudSnapshot.bombsLeft,
                keyHint = "空格",
                accent = Color(0xFFFFB52E),
                kind = ToolIconKind.BOMB,
                enabled = uiStatus == Status.PLAYING && !paused && !showExitConfirm,
                onTrigger = { inputController.triggerBomb() },
            )
            ToolButton(
                label = "梯子",
                count = hudSnapshot.laddersLeft,
                keyHint = "L / ↓+放",
                accent = Color(0xFF6EE86A),
                kind = ToolIconKind.LADDER,
                enabled = uiStatus == Status.PLAYING && !paused && !showExitConfirm,
                onTrigger = { inputController.triggerLadder() },
            )
            ToolButton(
                label = "砖块",
                count = hudSnapshot.bricksLeft,
                keyHint = "B / ↓+放",
                accent = Color(0xFFFF8266),
                kind = ToolIconKind.BRICK,
                enabled = uiStatus == Status.PLAYING && !paused && !showExitConfirm,
                onTrigger = { inputController.triggerBrick() },
            )
        }

        // -------- Overlays --------
        if (paused && uiStatus == Status.PLAYING && !showExitConfirm) {
            ModalScrim {
                DialogCard(title = "游戏已暂停") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { paused = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                        ) { Text("继续游戏（P / Esc）", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { restartLevel() }, modifier = Modifier.fillMaxWidth()) {
                            Text("重新开始本关（R）")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("显示梯子/砖块放置预览", color = BpText, fontSize = 14.sp)
                                Text("虚影显示下一次放置的位置与效果", color = BpTextDim, fontSize = 11.sp)
                            }
                            Switch(
                                checked = settings.showPreviews,
                                onCheckedChange = { onSettingsChanged(settings.copy(showPreviews = it)) },
                            )
                        }
                        OutlinedButton(onClick = { showExitConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (playtestFromEditor) "结束试玩并返回编辑器" else if (isCampaign) "返回世界地图" else "返回自制关卡列表")
                        }
                    }
                }
            }
        }

        if (uiStatus == Status.DEAD) {
            ModalScrim {
                DialogCard(title = "挑战失败") {
                    Text(
                        text = UiText.deathReasonZh(engine.deathReason),
                        color = Color(0xFFFF9E8F),
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    )
                    if (level.hints.isNotEmpty()) {
                        Text(
                            text = "提示：" + level.hints.joinToString(" / "),
                            color = BpTextDim,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { restartLevel() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                        ) { Text("立即重试（R）", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { exitDestination() }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                when {
                                    playtestFromEditor -> "返回编辑器修改"
                                    isCampaign -> "返回世界地图"
                                    else -> "返回自制关卡列表"
                                },
                            )
                        }
                    }
                }
            }
        }

        if (uiStatus == Status.WON) {
            val win = lastWin
            val nextId = if (isCampaign) {
                WorldMap.suggestedNextLevel(level.id, effectiveUnlocked, progress.cleared)
                    ?.takeIf { !WorldMap.isWarpNode(it) }
            } else null
            ModalScrim {
                DialogCard(
                    title = when {
                        playtestFromEditor -> "试玩成功！"
                        level.boss != null -> "Boss 击破 · 过关！"
                        else -> "关卡通过！"
                    },
                ) {
                    if (win != null) {
                        Text(
                            "用时：${UiText.formatDurationTicks(win.ticks)}    金币：${win.coins}/${win.coinsTotal}",
                            color = BpText,
                            fontSize = 14.sp,
                        )
                        Text(
                            "剩余道具：炸弹 ${win.bombsLeft} · 梯子 ${win.laddersLeft} · 砖块 ${win.bricksLeft}" +
                                if (win.bossDefeated && level.boss != null) " · Boss 已被击败，残余魔法方块全部消散！" else "",
                            color = BpTextDim,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                    }
                    if (level.warpTo != null && !isCampaign && !playtestFromEditor) {
                        Text("本关设有传送光环，踩上出口光环也可触发跳关。", color = BpIce, fontSize = 12.sp)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            playtestFromEditor -> {
                                Button(
                                    onClick = { onBackToEditor() },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                                ) { Text("返回编辑器继续完善", fontWeight = FontWeight.Bold) }
                                OutlinedButton(onClick = { restartLevel() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("再试玩一次")
                                }
                            }
                            nextId != null && nextId in effectiveUnlocked -> {
                                Button(
                                    onClick = { onLaunchCampaign(nextId) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                                ) { Text("下一关：$nextId（${com.geno1024.ai.mfbpa.game.campaign.Campaign.get(nextId)?.titleZh ?: ""}）", fontWeight = FontWeight.Bold) }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { restartLevel() }, modifier = Modifier.weight(1f)) { Text("重玩本关") }
                                    OutlinedButton(onClick = { exitDestination() }, modifier = Modifier.weight(1f)) { Text("世界地图") }
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { exitDestination() },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                                ) {
                                    Text(
                                        when {
                                            isCampaign -> "返回世界地图"
                                            else -> "返回自制关卡列表"
                                        },
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                OutlinedButton(onClick = { restartLevel() }, modifier = Modifier.fillMaxWidth()) { Text("重玩本关") }
                            }
                        }
                    }
                }
            }
        }

        if (uiStatus == Status.WARPED) {
            val targetId = engine.warpTargetId ?: level.warpTo.orEmpty()
            if (level.warpUnlocks != null) {
                // Z Warpship reached destination ring -> skip applied.
                val origin = ProgressData.warpOriginFor(level.id)
                val dest = level.warpUnlocks
                val granted = if (origin != null) WorldMap.warpUnlockSet(origin, dest) else setOf(dest)
                val skipped = granted.filter { it != dest && it !in progress.cleared }
                ModalScrim {
                    DialogCard(title = "跳关成功！飞船抵达 $dest") {
                        Text(
                            "你驾驶跳关飞船 $level.id 穿过了危险海域！",
                            color = BpGold,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "• 沿途跳过的关卡已全部变绿（可直接通行）：\n${UiText.summarizeNodeIds(skipped)}",
                            color = BpText,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Text(
                            "• 目的地 $dest 已解锁变绿，但按照跳关规则，仍需你亲自通关一次才会计入「已通关」！",
                            color = BpIce,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (targetId.isNotBlank() && targetId in effectiveUnlocked) {
                                Button(
                                    onClick = { onLaunchCampaign(targetId) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                                ) { Text("立即前往 $targetId 亲自通关", fontWeight = FontWeight.Bold) }
                            }
                            OutlinedButton(onClick = { exitDestination() }, modifier = Modifier.fillMaxWidth()) {
                                Text("返回世界地图查看绿色跳关路线")
                            }
                        }
                    }
                }
            } else {
                // Origin level found hidden ring -> offer boarding or continuing.
                ModalScrim {
                    DialogCard(title = "发现隐藏跳关船 $targetId！") {
                        Text(
                            "前方的神秘光环连接着隐藏跳关飞船 $targetId（已记录到世界地图，之后也可随时从地图登船）。",
                            color = BpText,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                        Text(
                            "跳关船规则：在限定时间内抵达飞船终点光环后，主线沿途跳过的关卡全部变绿可直接通行，但目的地关卡仍需亲自通关一次！",
                            color = BpGold,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (targetId in effectiveUnlocked) {
                                Button(
                                    onClick = { onLaunchCampaign(targetId) },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                                ) { Text("登船出发（$targetId）", fontWeight = FontWeight.Bold) }
                            }
                            OutlinedButton(
                                onClick = {
                                    engine.resumeAfterWarpDialog()
                                    uiStatus = engine.status
                                    inputController.clearAll()
                                    soundEngine.setGamePaused(false)
                                    soundEngine.resumeMusic()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("继续本关（返回光环旁继续探索）") }
                            OutlinedButton(onClick = { exitDestination() }, modifier = Modifier.fillMaxWidth()) {
                                Text("返回世界地图")
                            }
                        }
                    }
                }
            }
        }

        // Exit confirmation
        if (showExitConfirm) {
            ModalScrim {
                DialogCard(title = "离开当前关卡？") {
                    Text("当前关卡尚未通关的进度不会保留（已通关记录不受影响）。", color = BpTextDim, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showExitConfirm = false }, modifier = Modifier.weight(1f)) { Text("继续游戏") }
                        Button(
                            onClick = { exitDestination() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                        ) { Text("确认离开") }
                    }
                }
            }
        }
    }
}

private data class HudSnapshot(
    val remainingTargets: Int,
    val targetTotal: Int,
    val coins: Int,
    val coinsTotal: Int,
    val bombsLeft: Int,
    val laddersLeft: Int,
    val bricksLeft: Int,
    val remainingTimeSec: Int,
    val bossHp: Int,
    val bossMaxHp: Int,
    val signText: String?,
)

@Composable
private fun HudPill(text: String, color: Color) {
    Surface(color = Color(0x660A1626), shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SmallHudButton(text: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        color = Color(0xFF24476E),
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = text,
            color = BpText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ModalScrim(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB0000000))
            .clickable(enabled = false, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DialogCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .padding(16.dp)
            .widthIn(max = 540.dp),
        color = BpSurface,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, color = BpGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

// ---------------- Virtual D-pad ----------------

private fun directionsAtPosition(px: Float, py: Float, sizePx: Float): Set<PadDir> {
    val cx = sizePx * 0.5f
    val cy = sizePx * 0.5f
    val dx = px - cx
    val dy = py - cy
    val distSq = dx * dx + dy * dy
    val dead = sizePx * 0.17f
    if (distSq < dead * dead) return emptySet()
    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (deg < 0f) deg += 360f
    return when {
        deg < 22.5f || deg >= 337.5f -> setOf(PadDir.RIGHT)
        deg < 67.5f -> setOf(PadDir.RIGHT, PadDir.DOWN)
        deg < 112.5f -> setOf(PadDir.DOWN)
        deg < 157.5f -> setOf(PadDir.LEFT, PadDir.DOWN)
        deg < 202.5f -> setOf(PadDir.LEFT)
        deg < 247.5f -> setOf(PadDir.LEFT, PadDir.UP)
        deg < 292.5f -> setOf(PadDir.UP)
        else -> setOf(PadDir.UP, PadDir.RIGHT)
    }
}

@Composable
private fun VirtualDPad(
    enabled: Boolean,
    inputController: InputController,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf<Set<PadDir>>(emptySet()) }

    LaunchedEffect(enabled) {
        if (!enabled) {
            pressed = emptySet()
            inputController.setTouchDirections(emptySet())
        }
    }

    Box(
        modifier = modifier
            .size(152.dp)
            .pointerInput(enabled, inputController) {
                if (!enabled) {
                    pressed = emptySet()
                    inputController.setTouchDirections(emptySet())
                    return@pointerInput
                }
                val sizePx = size.width.toFloat()
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    val positions = mutableMapOf<PointerId, Offset>()
                    positions[first.id] = first.position
                    try {
                        while (true) {
                            val union = HashSet<PadDir>()
                            for (pos in positions.values) {
                                union += directionsAtPosition(pos.x, pos.y, sizePx)
                            }
                            if (union != pressed) {
                                pressed = union
                                inputController.setTouchDirections(union)
                            }
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                if (change.pressed) positions[change.id] = change.position
                                else positions.remove(change.id)
                            }
                            if (positions.isEmpty()) break
                        }
                    } finally {
                        pressed = emptySet()
                        inputController.setTouchDirections(emptySet())
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val strokeColor = Color(0xAA9CC6F5)
            val baseColor = Color(0xAA1B3452)

            // Cross shape
            drawRoundRect(
                color = baseColor,
                topLeft = Offset(0f, h * 0.3f),
                size = androidx.compose.ui.geometry.Size(w, h * 0.4f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f),
            )
            drawRoundRect(
                color = baseColor,
                topLeft = Offset(w * 0.3f, 0f),
                size = androidx.compose.ui.geometry.Size(w * 0.4f, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f),
            )

            // Active arm highlights
            val activeColor = Color(0xCCFFC83D)
            if (PadDir.UP in pressed) drawRect(activeColor, topLeft = Offset(w * 0.32f, h * 0.03f), size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.27f))
            if (PadDir.DOWN in pressed) drawRect(activeColor, topLeft = Offset(w * 0.32f, h * 0.7f), size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.27f))
            if (PadDir.LEFT in pressed) drawRect(activeColor, topLeft = Offset(w * 0.03f, h * 0.32f), size = androidx.compose.ui.geometry.Size(w * 0.27f, h * 0.36f))
            if (PadDir.RIGHT in pressed) drawRect(activeColor, topLeft = Offset(w * 0.7f, h * 0.32f), size = androidx.compose.ui.geometry.Size(w * 0.27f, h * 0.36f))

            drawRect(strokeColor, topLeft = Offset(1f, h * 0.3f + 1f), size = androidx.compose.ui.geometry.Size(w - 2f, h * 0.4f - 2f), style = Stroke(width = 3f))

            fun arrow(tipX: Float, tipY: Float, b1x: Float, b1y: Float, b2x: Float, b2y: Float) {
                val p = Path().apply {
                    moveTo(tipX, tipY)
                    lineTo(b1x, b1y)
                    lineTo(b2x, b2y)
                    close()
                }
                drawPath(p, Color(0xF0F4F7FB))
            }
            val cx = w / 2f
            val cy = h / 2f
            val aw = w * 0.085f
            arrow(cx, h * 0.09f, cx - aw, h * 0.2f, cx + aw, h * 0.2f)
            arrow(cx, h * 0.91f, cx - aw, h * 0.8f, cx + aw, h * 0.8f)
            arrow(w * 0.09f, cy, w * 0.2f, cy - aw, w * 0.2f, cy + aw)
            arrow(w * 0.91f, cy, w * 0.8f, cy - aw, w * 0.8f, cy + aw)
        }
    }
}

// ---------------- Tool buttons ----------------

private enum class ToolIconKind { BOMB, LADDER, BRICK }

@Composable
private fun ToolButton(
    label: String,
    count: Int,
    keyHint: String,
    accent: Color,
    kind: ToolIconKind,
    enabled: Boolean,
    onTrigger: () -> Unit,
) {
    val density = LocalDensity.current
    var flash by remember { mutableStateOf(false) }
    LaunchedEffect(flash) {
        if (flash) {
            delay(110)
            flash = false
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = BpTextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(70.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (flash) accent.copy(alpha = 0.45f) else Color(0xC41A3250))
                .border(2.dp, if (count > 0) accent else Color(0x66FFFFFF), RoundedCornerShape(14.dp))
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        flash = true
                        onTrigger()
                        // Drain until all fingers released (prevents ghost repeats).
                        while (true) {
                            val ev = awaitPointerEvent()
                            if (ev.changes.none { it.pressed }) break
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(26.dp)) {
                    val s = size.width / 16f
                    when (kind) {
                        ToolIconKind.BOMB -> {
                            drawCircle(Color(0xFF161922), radius = 6.2f * s, center = Offset(7.5f * s, 9f * s))
                            drawCircle(accent, radius = 6.2f * s, center = Offset(7.5f * s, 9f * s), style = Stroke(width = 1.2f * s))
                            drawRect(accent, topLeft = Offset(8f * s, 2f * s), size = androidx.compose.ui.geometry.Size(3f * s, 2.4f * s))
                            drawRect(Color(0xFFFFF3A0), topLeft = Offset(11f * s, 0.8f * s), size = androidx.compose.ui.geometry.Size(2.2f * s, 2.2f * s))
                        }
                        ToolIconKind.LADDER -> {
                            drawRect(accent, topLeft = Offset(3f * s, 1f * s), size = androidx.compose.ui.geometry.Size(2.4f * s, 14f * s))
                            drawRect(accent, topLeft = Offset(10.6f * s, 1f * s), size = androidx.compose.ui.geometry.Size(2.4f * s, 14f * s))
                            for (ry in listOf(3f, 7f, 11f)) {
                                drawRect(accent, topLeft = Offset(4f * s, ry * s), size = androidx.compose.ui.geometry.Size(8f * s, 2f * s))
                            }
                        }
                        ToolIconKind.BRICK -> {
                            drawRect(accent, topLeft = Offset(1f * s, 2f * s), size = androidx.compose.ui.geometry.Size(14f * s, 12f * s))
                            drawRect(Color(0xFFE8D0C0), topLeft = Offset(1f * s, 7.5f * s), size = androidx.compose.ui.geometry.Size(14f * s, 1.2f * s))
                            drawRect(Color(0xFFE8D0C0), topLeft = Offset(7.4f * s, 2f * s), size = androidx.compose.ui.geometry.Size(1.2f * s, 5.5f * s))
                            drawRect(Color(0xFFE8D0C0), topLeft = Offset(4f * s, 8.7f * s), size = androidx.compose.ui.geometry.Size(1.2f * s, 5.3f * s))
                            drawRect(Color(0xFFE8D0C0), topLeft = Offset(11f * s, 8.7f * s), size = androidx.compose.ui.geometry.Size(1.2f * s, 5.3f * s))
                        }
                    }
                }
                Text(
                    text = "x$count",
                    color = if (count > 0) BpText else Color(0xFF8FA1B8),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(keyHint, color = BpTextDim, fontSize = 9.sp)
    }
}
