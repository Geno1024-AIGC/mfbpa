package com.geno1024.ai.mfbpa.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geno1024.ai.mfbpa.data.GameSettings
import com.geno1024.ai.mfbpa.game.AssetPackOverride
import com.geno1024.ai.mfbpa.update.Mirrors
import com.geno1024.ai.mfbpa.update.UpdateError
import com.geno1024.ai.mfbpa.update.UpdateState
import com.geno1024.ai.mfbpa.update.UpdateViewModel
import com.geno1024.ai.mfbpa.ui.theme.BpGold
import com.geno1024.ai.mfbpa.ui.theme.BpGrass
import com.geno1024.ai.mfbpa.ui.theme.BpIce
import com.geno1024.ai.mfbpa.ui.theme.BpSkyDeep
import com.geno1024.ai.mfbpa.ui.theme.BpSurface
import com.geno1024.ai.mfbpa.ui.theme.BpSurfaceHigh
import com.geno1024.ai.mfbpa.ui.theme.BpText
import com.geno1024.ai.mfbpa.ui.theme.BpTextDim
import java.io.File

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onSettingsChanged: (GameSettings) -> Unit,
    overrideDir: File?,
    onRefreshAssets: () -> Unit,
    onResetProgress: () -> Unit,
    updateViewModel: UpdateViewModel,
    keyboardBridge: KeyboardBridge,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) { updateViewModel.recheckIfStale() }
    BackHandler { onBack() }

    DisposableEffect(keyboardBridge) {
        keyboardBridge.handler = { keyCode, isDown, _ ->
            if (isDown && keyCode == KeyEvent.KEYCODE_ESCAPE) {
                onBack()
                true
            } else false
        }
        onDispose { keyboardBridge.handler = null }
    }

    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val prerelease by updateViewModel.prerelease.collectAsStateWithLifecycle()
    val mirrorPrefix by updateViewModel.mirrorPrefix.collectAsStateWithLifecycle()
    val installMessage by updateViewModel.installMessage.collectAsStateWithLifecycle()

    var confirmReset by remember { mutableStateOf(false) }
    var showAssetHelp by remember { mutableStateOf(false) }
    var assetTick by remember { mutableStateOf(0) }
    var copiedTip by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedTip) {
        if (copiedTip != null) {
            kotlinx.coroutines.delay(2000)
            copiedTip = null
        }
    }

    Box(Modifier.fillMaxSize().background(BpSkyDeep)) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("设置与应用内更新", color = BpGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (copiedTip != null) {
                    Text(copiedTip!!, color = BpGrass, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp))
                }
                OutlinedButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                    Text("返回（Esc）")
                }
            }
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // Left: game & asset pack settings
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsCard(title = "声音与画面") {
                        SettingSwitchRow("背景音乐（芯片合成）", "自动按主题循环播放原创 BGM", settings.musicEnabled) {
                            onSettingsChanged(settings.copy(musicEnabled = it))
                        }
                        SettingSwitchRow("游戏音效", "移动、爆炸、金币、开关与 Boss 音效", settings.sfxEnabled) {
                            onSettingsChanged(settings.copy(sfxEnabled = it))
                        }
                        SettingSwitchRow("放置预览虚影", "显示下一次放梯子 / 砖块的位置（青色为砖块及是否上台阶，绿色为梯子）", settings.showPreviews) {
                            onSettingsChanged(settings.copy(showPreviews = it))
                        }
                    }

                    SettingsCard(title = "选关辅助") {
                        SettingSwitchRow("自由选关模式", "开启后所有非隐藏主线/支线关卡直接可玩；隐藏跳关船 Z 仍需找到光环发现。不改动真实通关记录", settings.freeSelectUnlocked) {
                            onSettingsChanged(settings.copy(freeSelectUnlocked = it))
                        }
                    }

                    SettingsCard(title = "本地素材包覆盖（可选）") {
                        Text(
                            "默认完全使用代码绘制像素画与合成音频，APK 不含任何第三方素材。开启后可在下面目录放入自己的同名文件。",
                            color = BpTextDim,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                        SettingSwitchRow("启用素材包覆盖目录", "缺少的同名文件自动回退内置版本", settings.assetPackEnabled) {
                            onSettingsChanged(settings.copy(assetPackEnabled = it))
                        }
                        Surface(color = Color(0xFF0B192C), shape = RoundedCornerShape(6.dp), modifier = Modifier.fillMaxWidth()) {
                            SelectionContainer {
                                Text(
                                    overrideDir?.absolutePath ?: "<外部存储不可用>",
                                    color = BpIce,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                        val (imgs, auds) = remember(assetTick, overrideDir, settings.assetPackEnabled) {
                            AssetPackOverride.presentSummary(if (settings.assetPackEnabled) overrideDir else null)
                        }
                        Text("当前识别到覆盖文件：图片 ${imgs.size} 个、音频 ${auds.size} 个", color = BpGrass, fontSize = 12.sp)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    assetTick++
                                    onRefreshAssets()
                                    copiedTip = "已重新扫描素材目录"
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text("刷新素材", fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = {
                                    val pkg = context.packageName
                                    ClipboardUtil.copy(context, "adb command", "adb push ./asset-pack/. /sdcard/Android/data/$pkg/files/asset-pack/")
                                    copiedTip = "已复制 adb 推送命令"
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text("复制 adb 命令", fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = { showAssetHelp = !showAssetHelp },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text(if (showAssetHelp) "收起文件名表" else "支持的文件名", fontSize = 12.sp) }
                        }
                        if (showAssetHelp) {
                            SelectionContainer {
                                Text(
                                    AssetPackOverride.instructionsZh(overrideDir?.absolutePath),
                                    color = BpText,
                                    fontSize = 11.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    ClipboardUtil.copy(context, "Asset pack README", AssetPackOverride.README_TEXT)
                                    copiedTip = "已复制完整覆盖说明（可存为 README）"
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text("复制完整覆盖说明", fontSize = 12.sp) }
                        }
                    }

                    SettingsCard(title = "冒险存档") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("清空已通关记录、跳关解锁与光标位置（不影响设置与自制关卡）", color = BpTextDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = { confirmReset = true },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) { Text("重置进度", color = Color(0xFFFF9E8F), fontSize = 12.sp) }
                        }
                    }
                }

                // Right: Channel A update UI
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsCard(title = "应用内更新（通道 A · GitHub Releases）") {
                        Text("当前安装版本：${updateViewModel.installedVersionName() ?: "未知"}", color = BpText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("版本比较只看五段版本号的 env 段；元数据永远直连 api.github.com，不经过镜像。", color = BpTextDim, fontSize = 11.sp, lineHeight = 16.sp)

                        // Channel choice
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ChannelChip("Canary 预览通道", prerelease, Modifier.weight(1f)) { updateViewModel.setPrerelease(true) }
                            ChannelChip("正式版通道", !prerelease, Modifier.weight(1f)) { updateViewModel.setPrerelease(false) }
                        }

                        // Explicit distinct visible states
                        when (val s = updateState) {
                            UpdateState.Idle, UpdateState.Checking -> {
                                UpdateBanner(
                                    color = BpIce,
                                    title = "正在检查更新…",
                                    body = "正在从 GitHub Releases 获取发布列表，请稍候。",
                                )
                            }
                            is UpdateState.UpToDate -> {
                                UpdateBanner(
                                    color = BpGrass,
                                    title = "已是最新版本",
                                    body = if (s.release != null) "当前通道最新版本：${s.release.version.stamp}" else "未获取到更新的发布版本。",
                                )
                                if (s.release != null) {
                                    OutlinedButton(
                                        onClick = { updateViewModel.download() },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    ) { Text("重新下载此版本 APK（${s.release.version.stamp}）", fontSize = 12.sp) }
                                }
                            }
                            is UpdateState.Available -> {
                                UpdateBanner(
                                    color = BpGold,
                                    title = "发现新版本：${s.release.version.stamp}",
                                    body = "标签 ${s.release.tagName} · 文件 ${s.release.asset.name}（约 ${"%.1f".format(s.release.asset.sizeBytes / 1048576.0)} MB）",
                                )
                                if (s.release.notes.isNotBlank()) {
                                    Surface(color = Color(0xFF0E1E35), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            s.release.notes,
                                            color = BpText,
                                            fontSize = 11.sp,
                                            lineHeight = 16.sp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 150.dp)
                                                .verticalScroll(rememberScrollState())
                                                .padding(8.dp),
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { updateViewModel.download() },
                                        colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    ) { Text("立即下载", fontWeight = FontWeight.Bold) }
                                    OutlinedButton(
                                        onClick = { updateViewModel.dismissCurrent() },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) { Text("忽略此版本提醒", fontSize = 12.sp) }
                                }
                                Text("忽略仅关闭角标提醒，不影响在本页下载安装。", color = BpTextDim, fontSize = 11.sp)
                            }
                            is UpdateState.Downloading -> {
                                UpdateBanner(
                                    color = BpIce,
                                    title = "正在下载 ${s.release.version.stamp}",
                                    body = "进度 ${s.percent}%（下载中不支持重复点击，请稍候）",
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .background(Color(0xFF0B192C), RoundedCornerShape(6.dp)),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth((s.percent.coerceIn(0, 100) / 100f))
                                            .height(12.dp)
                                            .background(BpGold, RoundedCornerShape(6.dp)),
                                    )
                                }
                            }
                            is UpdateState.Ready -> {
                                UpdateBanner(
                                    color = BpGrass,
                                    title = "APK 下载完成：${s.release.version.stamp}",
                                    body = "文件已保存至应用缓存目录（${s.apk.name}），大小校验通过。",
                                )
                                if (s.needsPermission) {
                                    Text("首次安装需要授予「安装未知应用」权限，授权后返回本页再点安装。", color = Color(0xFFFFC27A), fontSize = 12.sp)
                                }
                                Button(
                                    onClick = { updateViewModel.installReady() },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = BpGrass, contentColor = Color(0xFF072000)),
                                ) {
                                    Text(if (s.needsPermission) "去开启「安装未知应用」权限" else "安装更新", fontWeight = FontWeight.Bold)
                                }
                            }
                            is UpdateState.Failed -> {
                                val isDownloadFailure = s.release != null
                                val detail = when (s.error) {
                                    UpdateError.NETWORK -> "网络连接失败：元数据请求需直连 GitHub，请检查网络连接或稍后重试。"
                                    UpdateError.RATE_LIMIT -> "GitHub API 请求频率超限：请稍后再试，或切换到正式版/预览通道后手动重试。"
                                    UpdateError.NO_RELEASE -> "当前所选通道没有已发布的带 .apk 附件的版本。"
                                    UpdateError.UNREADABLE -> "返回的版本数据无法解析或发布信息不完整。"
                                    UpdateError.VERSION -> "版本号无法识别：已安装或远端版本号不符合五段格式，已安全拒绝提示更新。"
                                    UpdateError.DOWNLOAD -> "APK 下载失败：所选镜像及兜底预设均未能完成下载或校验，请切换下载源重试。"
                                }
                                UpdateBanner(
                                    color = Color(0xFFFF6B6B),
                                    title = if (isDownloadFailure) "下载失败（未静默失败）" else "检查失败（未静默失败）",
                                    body = detail,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isDownloadFailure) {
                                        Button(
                                            onClick = { updateViewModel.download() },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        ) { Text("重试下载", fontSize = 12.sp) }
                                    }
                                    OutlinedButton(
                                        onClick = { updateViewModel.check() },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) { Text("重新检查版本", fontSize = 12.sp) }
                                }
                            }
                        }

                        if (installMessage != null) {
                            Surface(color = Color(0xFF2B3F5E), shape = RoundedCornerShape(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                    Text(installMessage!!, color = BpText, fontSize = 12.sp, modifier = Modifier.weight(1f), lineHeight = 18.sp)
                                    Text("知道了", color = BpGold, fontSize = 12.sp, modifier = Modifier.clickable { updateViewModel.clearInstallMessage() }.padding(6.dp))
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { updateViewModel.check() },
                            enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        ) { Text("手动检查更新", fontSize = 12.sp) }
                    }

                    SettingsCard(title = "APK 下载镜像源（仅用于下载 APK）") {
                        Text("镜像只加速文件下载；版本元数据仍直连 GitHub。下载时选中源优先，其余三个预设依次兜底。", color = BpTextDim, fontSize = 11.sp, lineHeight = 16.sp)
                        val currentResolved = Mirrors.resolve(mirrorPrefix)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Mirrors.PRESETS.take(2).forEach { m ->
                                MirrorChip(m.label, currentResolved.prefix.trimEnd('/') == m.prefix.trimEnd('/'), Modifier.weight(1f)) {
                                    updateViewModel.setMirrorPrefix(m.prefix)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Mirrors.PRESETS.drop(2).forEach { m ->
                                MirrorChip(m.label, currentResolved.prefix.trimEnd('/') == m.prefix.trimEnd('/'), Modifier.weight(1f)) {
                                    updateViewModel.setMirrorPrefix(m.prefix)
                                }
                            }
                        }
                        var customInput by remember(mirrorPrefix) { mutableStateOf(mirrorPrefix) }
                        OutlinedTextField(
                            value = customInput,
                            onValueChange = { customInput = it },
                            label = { Text("自定义 prefix（留空为 GitHub 直连）", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = BpText),
                        )
                        Button(
                            onClick = { updateViewModel.setMirrorPrefix(customInput) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) { Text("保存下载源", fontSize = 12.sp) }
                        Text(
                            "当前生效：${currentResolved.label}\n下载回退顺序：${Mirrors.candidates(mirrorPrefix).joinToString(" → ") { it.label }}",
                            color = BpTextDim,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }

        if (confirmReset) {
            Box(
                Modifier.fillMaxSize().background(Color(0xB0000000)).clickable(enabled = false, onClick = {}),
                contentAlignment = Alignment.Center,
            ) {
                Surface(color = BpSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.width(420.dp)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("确认重置冒险进度？", color = BpGold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("将清空全部已通关标记、跳关变绿授权、已发现跳关船与最佳金币，只保留 1-1 解锁。此操作不可撤销。", color = BpText, fontSize = 13.sp, lineHeight = 20.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { confirmReset = false }, modifier = Modifier.weight(1f)) { Text("取消") }
                            Button(
                                onClick = {
                                    onResetProgress()
                                    confirmReset = false
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE05A47), contentColor = Color.White),
                            ) { Text("确认重置") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(color = BpSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = BpGold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, color = BpText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = BpTextDim, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ChannelChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(if (selected) BpGold.copy(alpha = 0.22f) else BpSurfaceHigh, RoundedCornerShape(8.dp))
            .border(1.5.dp, if (selected) BpGold else Color(0xFF335173), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) BpGold else BpText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MirrorChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .background(if (selected) BpGrass.copy(alpha = 0.22f) else BpSurfaceHigh, RoundedCornerShape(8.dp))
            .border(1.5.dp, if (selected) BpGrass else Color(0xFF335173), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) BpGrass else BpText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun UpdateBanner(color: Color, title: String, body: String) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(body, color = BpText, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
