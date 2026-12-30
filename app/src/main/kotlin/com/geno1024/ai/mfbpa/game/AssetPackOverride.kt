package com.geno1024.ai.mfbpa.game

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.geno1024.ai.mfbpa.game.audio.SfxLibrary
import java.io.File

/**
 * Optional local asset-pack override hook.
 *
 * - Never bundled in `src/main/assets` or `res` and never committed (`/asset-pack/` is gitignored).
 * - Only consulted at runtime when the user enables it in Settings and points the app at a folder
 *   containing user-supplied files (e.g. `adb push` into `Android/data/<pkg>/files/asset-pack/`).
 * - Missing files silently fall back to the built-in code-drawn pixel art and synthesized chiptune audio.
 */
object AssetPackOverride {

    /** Sprite names understood by [game.render.GameView] (`<name>.png`). */
    val supportedImageNames: List<String> = listOf(
        "mario",
        "mario_climb",
        "mario_win",
        "mario_dead",
        "wood",
        "crate",
        "brick",
        "iron",
        "ice",
        "ground",
        "steel",
        "ladder",
        "water",
        "lava",
        "gate",
        "switch_on",
        "switch_off",
        "switch_broken",
        "cannon_l",
        "cannon_r",
        "bomb",
        "coin",
        "ring",
        "sign",
        "hedgehog",
        "kamek",
        "bowser",
    )

    /** Audio names understood by `SoundEngine` (`<name>.ogg` or `<name>.wav`). */
    val supportedAudioNames: List<String> = SfxLibrary.sfxNames + SfxLibrary.bgmNames

    val README_TEXT: String = buildString {
        appendLine("Mario Forever: Block Party Android — 本地素材包覆盖说明 (Asset Pack Override)")
        appendLine()
        appendLine("本游戏默认 100% 使用原创代码绘制像素画与程序合成芯片音乐/音效，APK 内不含任何任天堂/Softendo 素材。")
        appendLine("如果你在自己设备上拥有合法的素材文件，可在「设置 → 素材包覆盖」开启后，把文件放入指定文件夹：")
        appendLine()
        appendLine("目录（推荐，可用 adb 推送）：")
        appendLine("  adb push ./asset-pack/. /sdcard/Android/data/<应用包名>/files/asset-pack/")
        appendLine("调试版应用包名为 com.geno1024.ai.mfbpa.debug，正式版为 com.geno1024.ai.mfbpa。")
        appendLine()
        appendLine("1. 图片覆盖（PNG，透明背景，任意尺寸按最近邻缩放，16×16 或 32×32 效果最佳）：")
        for (name in supportedImageNames) appendLine("  - $name.png")
        appendLine("  其中 wood/crate/brick 等 1 格图块按 16×16 绘制；mario 为 16×16；kamek/bowser 为 32×32。")
        appendLine()
        appendLine("2. 音效与音乐覆盖（支持 .ogg 或 .wav，同名 .ogg 优先）：")
        for (name in supportedAudioNames) appendLine("  - $name.ogg （或 $name.wav）")
        appendLine("  音效列表：${SfxLibrary.sfxNames.joinToString(", ")}")
        appendLine("  音乐列表：${SfxLibrary.bgmNames.joinToString(", ")}（循环播放）")
        appendLine()
        appendLine("未提供的同名文件会自动回退到内置绘制/合成版本。删除文件或关闭开关即可恢复默认。")
    }

    fun instructionsZh(activeDirPath: String?): String = buildString {
        appendLine("在下方目录放入你自己的同名素材文件（APK 不会内置任何第三方素材）：")
        appendLine(activeDirPath ?: "<应用外部文件目录>/asset-pack")
        appendLine()
        appendLine("图片（.png）：${supportedImageNames.joinToString(", ") { "$it.png" }}")
        appendLine("音效（.ogg / .wav）：${SfxLibrary.sfxNames.joinToString(", ")}")
        appendLine("背景音乐（.ogg / .wav）：${SfxLibrary.bgmNames.joinToString(", ")}")
        appendLine("缺少的文件自动使用内置像素画与芯片合成音。也可用 adb 推送，详见 README。")
    }

    /** Sanitizes logical names so overrides can never escape the override directory. */
    fun sanitizeName(raw: String): String =
        raw.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(48)

    /** Returns `<dir>/<name>.png` if it exists and is a readable file, else null. */
    fun imageFile(dir: File?, name: String): File? {
        if (dir == null || !dir.isDirectory) return null
        val safe = sanitizeName(name)
        if (safe.isEmpty()) return null
        val f = File(dir, "$safe.png")
        return if (f.isFile && f.canRead()) f else null
    }

    /** Returns `<dir>/<name>.ogg` or `<dir>/<name>.wav` if present, preferring `.ogg`. */
    fun audioFile(dir: File?, name: String): File? {
        if (dir == null || !dir.isDirectory) return null
        val safe = sanitizeName(name)
        if (safe.isEmpty()) return null
        val ogg = File(dir, "$safe.ogg")
        if (ogg.isFile && ogg.canRead()) return ogg
        val wav = File(dir, "$safe.wav")
        if (wav.isFile && wav.canRead()) return wav
        return null
    }

    /** Decodes an override PNG on demand, or null when absent/corrupt. Never throws. */
    fun decodeImage(dir: File?, name: String): Bitmap? {
        val f = imageFile(dir, name) ?: return null
        return runCatching {
            BitmapFactory.decodeFile(f.absolutePath)?.also { bmp ->
                // Ensure nearest-neighbor look when scaled by Canvas.
                bmp.density = Bitmap.DENSITY_NONE
            }
        }.getOrNull()
    }

    /** Lists which supported names are currently present in [dir] (for Settings status display). */
    fun presentSummary(dir: File?): Pair<List<String>, List<String>> {
        val images = supportedImageNames.filter { imageFile(dir, it) != null }
        val audios = supportedAudioNames.filter { audioFile(dir, it) != null }
        return images to audios
    }
}
