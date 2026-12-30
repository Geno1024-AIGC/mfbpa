package com.geno1024.ai.mfbpa.data

import android.content.Context
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.ProgressData
import com.geno1024.ai.mfbpa.game.WorldMap
import java.io.File
import java.text.Normalizer

/** Persisted user preferences (audio, previews, debug free-select, asset overrides). */
data class GameSettings(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val showPreviews: Boolean = true,
    val freeSelectUnlocked: Boolean = false,
    val assetPackEnabled: Boolean = true,
)

class SettingsRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): GameSettings = GameSettings(
        musicEnabled = prefs.getBoolean(KEY_MUSIC, true),
        sfxEnabled = prefs.getBoolean(KEY_SFX, true),
        showPreviews = prefs.getBoolean(KEY_PREVIEWS, true),
        freeSelectUnlocked = prefs.getBoolean(KEY_FREE_SELECT, false),
        assetPackEnabled = prefs.getBoolean(KEY_ASSET_PACK, true),
    )

    fun save(settings: GameSettings) {
        prefs.edit()
            .putBoolean(KEY_MUSIC, settings.musicEnabled)
            .putBoolean(KEY_SFX, settings.sfxEnabled)
            .putBoolean(KEY_PREVIEWS, settings.showPreviews)
            .putBoolean(KEY_FREE_SELECT, settings.freeSelectUnlocked)
            .putBoolean(KEY_ASSET_PACK, settings.assetPackEnabled)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "mfbpa_settings"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_SFX = "sfx_enabled"
        private const val KEY_PREVIEWS = "show_previews"
        private const val KEY_FREE_SELECT = "free_select_unlocked"
        private const val KEY_ASSET_PACK = "asset_pack_enabled"
    }
}

/** Persists [ProgressData] as JSON in SharedPreferences and exposes immutable snapshots. */
class ProgressRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var cached: ProgressData = ProgressData.fromJson(prefs.getString(KEY_JSON, null))

    @Synchronized
    fun snapshot(): ProgressData = copyOf(cached)

    @Synchronized
    fun mutate(block: (ProgressData) -> Unit): ProgressData {
        block(cached)
        persist()
        return copyOf(cached)
    }

    @Synchronized
    fun reset(): ProgressData {
        cached = ProgressData()
        persist()
        return copyOf(cached)
    }

    private fun persist() {
        prefs.edit().putString(KEY_JSON, cached.toJson().toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "mfbpa_progress"
        private const val KEY_JSON = "progress_json"

        fun copyOf(source: ProgressData): ProgressData = ProgressData(
            cleared = source.cleared.toMutableSet(),
            warpGranted = source.warpGranted.toMutableSet(),
            discoveredWarps = source.discoveredWarps.toMutableSet(),
            bestCoins = source.bestCoins.toMutableMap(),
            lastPlayedNode = source.lastPlayedNode,
            cursorNode = source.cursorNode,
        )

        /** Set of level IDs playable from the map given settings & progress. */
        fun effectiveUnlocked(progress: ProgressData, freeSelectAll: Boolean): Set<String> {
            val base = progress.unlocked
            if (!freeSelectAll) return base
            val all = HashSet(base)
            for (id in WorldMap.nodesById.keys) {
                if (!WorldMap.isWarpNode(id)) all += id
            }
            return all
        }
    }
}

/** Stores custom/imported/editor levels as individual JSON files in internal storage. */
class CustomLevelStore(context: Context) {
    private val appContext = context.applicationContext
    val directory: File = File(appContext.filesDir, "custom_levels")

    fun list(): List<LevelData> {
        val dir = directory
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("json", ignoreCase = true) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .mapNotNull { file ->
                runCatching { LevelData.fromJson(file.readText(Charsets.UTF_8)) }.getOrNull()
            }
    }

    /** Returns a new unique ID derived from [baseId] not clashing with existing campaign IDs unless requested. */
    fun uniqueId(baseId: String): String {
        val cleaned = sanitizeId(baseId)
        val existing = list().map { it.id }.toHashSet()
        if (cleaned !in existing) return cleaned
        var n = 2
        while ("$cleaned-$n" in existing) n++
        return "$cleaned-$n"
    }

    /** Saves (overwriting the file belonging to a level with the same custom key) and returns stored file. */
    fun save(level: LevelData): File {
        require(level.validate().isEmpty()) { level.validate().joinToString("\n") }
        directory.mkdirs()
        val safeFileName = sanitizeId(level.id) + ".json"
        val target = File(directory, safeFileName)
        val tmp = File(directory, "$safeFileName.tmp")
        tmp.writeText(level.toJsonString(), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(level.toJsonString(), Charsets.UTF_8)
            tmp.delete()
        }
        return target
    }

    fun saveAsCopy(level: LevelData): File {
        val copy = level.copy(id = uniqueId(level.id))
        return save(copy)
    }

    fun delete(level: LevelData): Boolean {
        val f = File(directory, sanitizeId(level.id) + ".json")
        return !f.exists() || f.delete()
    }

    companion object {
        fun sanitizeId(raw: String): String {
            val normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFKC)
            val cleaned = normalized.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_').take(24)
            return cleaned.ifBlank { "custom" }
        }
    }
}
