package com.geno1024.ai.mfbpa.ui

import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geno1024.ai.mfbpa.data.CustomLevelStore
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.campaign.Campaign
import com.geno1024.ai.mfbpa.ui.theme.BpGold
import com.geno1024.ai.mfbpa.ui.theme.BpGrass
import com.geno1024.ai.mfbpa.ui.theme.BpIce
import com.geno1024.ai.mfbpa.ui.theme.BpSkyDeep
import com.geno1024.ai.mfbpa.ui.theme.BpSurface
import com.geno1024.ai.mfbpa.ui.theme.BpSurfaceHigh
import com.geno1024.ai.mfbpa.ui.theme.BpText
import com.geno1024.ai.mfbpa.ui.theme.BpTextDim
import kotlinx.coroutines.delay

@Composable
fun CustomLibraryScreen(
    store: CustomLevelStore,
    keyboardBridge: KeyboardBridge,
    onPlay: (LevelData) -> Unit,
    onEdit: (LevelData, String?) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    var levels by remember { mutableStateOf(store.list()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<LevelData?>(null) }
    var showTemplatePicker by remember { mutableStateOf(false) }
    var exportTarget by remember { mutableStateOf<LevelData?>(null) }

    fun refresh() {
        levels = store.list()
    }

    fun showMsg(msg: String, isError: Boolean = false) {
        statusMessage = msg
        statusIsError = isError
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(3200)
            statusMessage = null
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(Charsets.UTF_8)
                } ?: throw IllegalArgumentException("无法读取所选文件")
                val parsed = LevelData.fromJson(text)
                val unique = parsed.copy(id = store.uniqueId(parsed.id.take(20)))
                val errors = unique.validate()
                if (errors.isNotEmpty()) {
                    showMsg("导入失败，关卡校验未通过：${errors.first()}", isError = true)
                } else {
                    store.save(unique)
                    refresh()
                    showMsg("已导入关卡 ${unique.id}（${unique.titleZh}）")
                }
            } catch (e: Exception) {
                showMsg("导入失败：JSON 格式无效或不是本游戏的关卡文件（${e.message ?: "解析异常"}）", isError = true)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val target = exportTarget
        exportTarget = null
        if (uri != null && target != null) {
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(target.toJsonString().toByteArray(Charsets.UTF_8))
                } ?: throw IllegalArgumentException("无法写入目标文件")
                showMsg("已导出 ${target.id}.json")
            } catch (e: Exception) {
                showMsg("导出失败：${e.message ?: "写入异常"}，可改用「复制 JSON」", isError = true)
            }
        }
    }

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

    Box(Modifier.fillMaxSize().background(BpSkyDeep)) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("自制关卡库", color = BpGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("保存在本机内部存储（files/custom_levels/*.json），支持导入导出与随时试玩", color = BpTextDim, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("返回标题")
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        val newDraft = EditorTemplates.blankDraft().copy(id = store.uniqueId("my_level").take(24))
                        onEdit(newDraft, null)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BpGold, contentColor = Color(0xFF231800)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) { Text("＋ 新建关卡", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                OutlinedButton(
                    onClick = { showTemplatePicker = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) { Text("从战役关卡复制模板", fontSize = 13.sp) }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) { Text("导入 JSON 文件", fontSize = 13.sp) }
                Spacer(Modifier.weight(1f))
                if (statusMessage != null) {
                    Text(
                        statusMessage!!,
                        color = if (statusIsError) Color(0xFFFF9E8F) else BpGrass,
                        fontSize = 12.sp,
                        modifier = Modifier.width(360.dp),
                        maxLines = 2,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (levels.isEmpty()) {
                Surface(color = BpSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("还没有自制关卡", color = BpText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "点击上方「新建关卡」从零绘制，或「从战役关卡复制模板」在 101 关基础上改造。\n也可以把朋友分享的 JSON 文件通过「导入 JSON 文件」加进来。",
                            color = BpTextDim,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                    items(levels, key = { it.id }) { lv ->
                        val errs = lv.validate()
                        Surface(color = BpSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(lv.id, color = BpIce, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(lv.titleZh, color = BpText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        Surface(
                                            color = if (errs.isEmpty()) BpGrass.copy(alpha = 0.18f) else Color(0x33E05A47),
                                            shape = RoundedCornerShape(4.dp),
                                        ) {
                                            Text(
                                                if (errs.isEmpty()) "可游玩" else "配置有误 (${errs.size})",
                                                color = if (errs.isEmpty()) BpGrass else Color(0xFFFF9E8F),
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        "主题：${lv.theme.labelZh}  ·  ${lv.gridWidth}×${lv.gridHeight}  ·  弹${lv.bombs}/梯${lv.ladders}/砖${lv.bricks}" +
                                            (lv.boss?.let { "  ·  Boss: ${UiText.bossLabel(it.type)}" } ?: "") +
                                            (if (lv.warpTo != null) "  ·  光环→${lv.warpTo}" else ""),
                                        color = BpTextDim,
                                        fontSize = 11.sp,
                                    )
                                    if (errs.isNotEmpty()) {
                                        Text(errs.take(2).joinToString("；"), color = Color(0xFFFF9E8F), fontSize = 10.sp, maxLines = 1)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onPlay(lv) },
                                    enabled = errs.isEmpty(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                ) { Text("游玩", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = { onEdit(lv.copy(), lv.id) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                ) { Text("编辑", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = {
                                        exportTarget = lv
                                        exportLauncher.launch("${CustomLevelStore.sanitizeId(lv.id)}.json")
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                ) { Text("导出", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = {
                                        ClipboardUtil.copy(context, "Level JSON", lv.toJsonString())
                                        showMsg("已复制 ${lv.id} 的 JSON 到剪贴板")
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                ) { Text("复制 JSON", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = { pendingDelete = lv },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                ) { Text("删除", color = Color(0xFFFF9E8F), fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }

        // Delete confirmation
        pendingDelete?.let { target ->
            LibraryModal {
                Text("删除关卡 ${target.id}？", color = BpGold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("将从本机存储中删除「${target.titleZh}」（${target.id}.json），此操作不可撤销。", color = BpText, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { pendingDelete = null }, modifier = Modifier.weight(1f)) { Text("取消") }
                    Button(
                        onClick = {
                            store.delete(target)
                            refresh()
                            pendingDelete = null
                            showMsg("已删除 ${target.id}")
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE05A47), contentColor = Color.White),
                    ) { Text("确认删除") }
                }
            }
        }

        // Campaign template picker
        if (showTemplatePicker) {
            var query by remember { mutableStateOf("") }
            val filtered = remember(query) {
                val q = query.trim()
                if (q.isEmpty()) Campaign.levels
                else Campaign.levels.filter {
                    it.id.contains(q, ignoreCase = true) ||
                        it.titleZh.contains(q, ignoreCase = true) ||
                        it.theme.labelZh.contains(q, ignoreCase = true)
                }
            }
            LibraryModal(widthDp = 660, maxHeightFraction = 0.88f) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("选择战役模板（共 ${Campaign.levels.size} 关，隐藏跳关船也可复制）", color = BpGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { showTemplatePicker = false }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("关闭", fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("搜索关卡编号（如 1-7、B-3）或中文名/主题", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(color = BpText, fontSize = 13.sp),
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().height(240.dp)) {
                    items(filtered, key = { it.id }) { tpl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BpSurfaceHigh, RoundedCornerShape(8.dp))
                                .clickable {
                                    val newId = store.uniqueId((tpl.id + "_my").take(20))
                                    val copy = tpl.copy(
                                        id = newId,
                                        titleZh = tpl.titleZh + "·改",
                                        warpTo = null,
                                        warpUnlocks = null,
                                        timeLimitSec = if (tpl.warpUnlocks != null) 0 else tpl.timeLimitSec,
                                    )
                                    showTemplatePicker = false
                                    onEdit(copy, null)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tpl.id, color = BpIce, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(46.dp))
                            Text(tpl.titleZh, color = BpText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(tpl.theme.labelZh, color = BpTextDim, fontSize = 11.sp)
                            Spacer(Modifier.width(8.dp))
                            Text("复制并编辑 →", color = BpGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryModal(
    widthDp: Int = 420,
    maxHeightFraction: Float = 0.85f,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB0000000)).clickable(enabled = false, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = BpSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .padding(16.dp)
                .width(widthDp.dp)
                .border(1.dp, Color(0x333E6590), RoundedCornerShape(14.dp)),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { content() }
        }
    }
}
