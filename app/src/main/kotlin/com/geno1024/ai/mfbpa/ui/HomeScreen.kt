package com.geno1024.ai.mfbpa.ui

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geno1024.ai.mfbpa.game.ProgressData
import com.geno1024.ai.mfbpa.game.WorldMap
import com.geno1024.ai.mfbpa.ui.theme.BpGold
import com.geno1024.ai.mfbpa.ui.theme.BpGrass
import com.geno1024.ai.mfbpa.ui.theme.BpIce
import com.geno1024.ai.mfbpa.ui.theme.BpSkyDeep
import com.geno1024.ai.mfbpa.ui.theme.BpSurface
import com.geno1024.ai.mfbpa.ui.theme.BpSurfaceHigh
import com.geno1024.ai.mfbpa.ui.theme.BpText
import com.geno1024.ai.mfbpa.ui.theme.BpTextDim

@Composable
fun HomeScreen(
    progress: ProgressData,
    effectiveUnlocked: Set<String>,
    installedVersion: String?,
    updateBadgeVisible: Boolean,
    updateBadgeText: String,
    customCount: Int,
    keyboardBridge: KeyboardBridge,
    onOpenMap: () -> Unit,
    onContinueLast: () -> Unit,
    onOpenEditorNew: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val lastId = progress.lastPlayedNode.takeIf { it in WorldMap.nodesById } ?: "1-1"
    val canContinue = lastId in effectiveUnlocked

    DisposableEffect(keyboardBridge, lastId, canContinue) {
        keyboardBridge.handler = { keyCode, isDown, repeatCount ->
            if (isDown && repeatCount == 0 && (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                onOpenMap()
                true
            } else false
        }
        onDispose { keyboardBridge.handler = null }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B1B33), Color(0xFF173A64), Color(0xFF225382)),
                ),
            ),
    ) {
        // Decorative pixel blocks along bottom backdrop
        Canvas(Modifier.fillMaxWidth().height(86.dp).align(Alignment.BottomCenter)) {
            val unit = size.width / 44f
            for (i in 0 until 44) {
                val groundH = if (i % 9 in 3..5) unit * 1.4f else unit * 0.7f
                drawRect(
                    Color(0x33061A0F),
                    topLeft = Offset(i * unit, size.height - groundH),
                    size = Size(unit + 0.5f, groundH),
                )
            }
            // Scattered magic W blocks & coins
            val spots = listOf(3 to 0.55f, 4 to 0.55f, 12 to 0.35f, 13 to 0.35f, 21 to 0.6f, 30 to 0.4f, 31 to 0.4f, 39 to 0.5f)
            for ((ix, yf) in spots) {
                drawRect(Color(0x33E48428), topLeft = Offset(ix * unit, size.height * yf - 40f), size = Size(unit * 0.8f, unit * 0.8f))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            // Left hero column
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "MARIO FOREVER",
                    color = BpIce,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 4.sp,
                )
                Text(
                    "BLOCK PARTY",
                    color = BpGold,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                )
                Text(
                    "方块派对 · 安卓像素重制版",
                    color = BpText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeatureTag("101 关原版结构", BpGrass)
                    FeatureTag("原创代码像素画", BpGold)
                    FeatureTag("程序合成芯片音", BpIce)
                }
                Spacer(Modifier.height(12.dp))
                val clearedCount = progress.cleared.count { WorldMap.nodesById[it] != null }
                Text(
                    "冒险进度：已通关 $clearedCount / 101  ·  已发现跳关船 ${progress.discoveredWarps.size}/3",
                    color = BpText,
                    fontSize = 14.sp,
                )
                Text(
                    "不用跳跃，靠梯子、砖块与炸弹解谜开路！",
                    color = BpTextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    "版本 ${installedVersion ?: "未知"}",
                    color = BpTextDim,
                    fontSize = 11.sp,
                )
            }

            // Right menu column
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) {
                MenuButton(
                    title = "冒险世界地图",
                    subtitle = "探索四座主岛、三条支线与隐藏跳关船（101 关）",
                    primary = true,
                    onClick = onOpenMap,
                )
                MenuButton(
                    title = if (canContinue) "继续上次：$lastId" else "继续冒险（$lastId 未解锁）",
                    subtitle = "快速回到上次游玩的关卡",
                    enabled = canContinue,
                    onClick = onContinueLast,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f)) {
                        MenuButton(
                            title = "关卡编辑器",
                            subtitle = "自制 / JSON",
                            compact = true,
                            onClick = onOpenEditorNew,
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        MenuButton(
                            title = "自制关卡库",
                            subtitle = "已存 $customCount 个",
                            compact = true,
                            onClick = onOpenLibrary,
                        )
                    }
                }
                Box(Modifier.fillMaxWidth()) {
                    MenuButton(
                        title = "设置 · 应用内更新 · 素材包",
                        subtitle = if (updateBadgeVisible) "🔔 $updateBadgeText" else "音量、预览虚影、自由选关、镜像源与更新",
                        accentBadge = updateBadgeVisible,
                        onClick = onOpenSettings,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureTag(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

@Composable
private fun MenuButton(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    accentBadge: Boolean = false,
) {
    val bg = when {
        !enabled -> Color(0xFF1E324B)
        primary -> BpGold
        else -> Color(0xE6162B47)
    }
    val fg = when {
        !enabled -> Color(0xFF7B90AA)
        primary -> Color(0xFF231800)
        else -> BpText
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.5.dp, if (accentBadge) BpGold else if (primary) BpGold else Color(0x553E6590), RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = fg, fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.Bold)
            if (!compact) {
                Text(
                    subtitle,
                    color = if (primary) Color(0xCC4A3200) else BpTextDim,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            } else {
                Text(subtitle, color = if (enabled) BpTextDim else fg, fontSize = 10.sp)
            }
        }
        if (accentBadge) {
            Box(Modifier.size(10.dp).background(BpGrass, CircleShape))
        }
    }
}
