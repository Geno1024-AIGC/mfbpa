package com.geno1024.ai.mfbpa.update

import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

data class ReleaseInfo(
    val version: AppVersion,
    val tagName: String,
    val notes: String,
    val publishedAt: Long,
    val asset: ReleaseAsset,
) {
    companion object {
        private const val MAX_NOTES = 2_000
        const val ASSET_PREFIX = "mfbpa-"

        /**
         * Parses `/releases` JSON for one channel (`prerelease = true` for canary,
         * `false` for formal releases). Releases without an `.apk` asset or still
         * in draft are skipped. A matching release whose version stamp cannot be
         * read is a hard VERSION error, never silently treated as newer or older.
         */
        fun parseList(json: String, prerelease: Boolean = true): List<ReleaseInfo> {
            val array = try {
                JSONArray(json)
            } catch (e: Exception) {
                throw UpdateException(UpdateError.UNREADABLE, e)
            }
            val result = mutableListOf<ReleaseInfo>()
            for (i in 0 until array.length()) {
                val root = array.optJSONObject(i) ?: continue
                if (root.optBoolean("draft", false)) continue
                if (root.optBoolean("prerelease", false) != prerelease) continue
                parseOne(root)?.let { result += it }
            }
            return result
        }

        private fun parseOne(root: JSONObject): ReleaseInfo? {
            val assets = root.optJSONArray("assets") ?: return null
            var chosen: ReleaseAsset? = null
            for (i in 0 until assets.length()) {
                val candidate = assets.optJSONObject(i) ?: continue
                val name = candidate.optString("name")
                val url = candidate.optString("browser_download_url")
                // Exact `.apk` suffix, matching the download whitelist.
                if (!name.endsWith(".apk") || url.isBlank()) continue
                val asset = ReleaseAsset(
                    name = name,
                    downloadUrl = url,
                    sizeBytes = candidate.optLong("size", 0L),
                )
                if (chosen == null || name.startsWith(ASSET_PREFIX)) {
                    chosen = asset
                    if (name.startsWith(ASSET_PREFIX)) break
                }
            }
            val asset = chosen ?: return null

            val version = listOf(
                root.optString("name"),
                root.optString("tag_name"),
                asset.name,
            ).firstNotNullOfOrNull { AppVersion.parse(it) }
                ?: throw UpdateException(UpdateError.VERSION)

            return ReleaseInfo(
                version = version,
                tagName = root.optString("tag_name"),
                notes = root.optString("body").replace("`", "").trim().take(MAX_NOTES),
                publishedAt = publishedAt(root.optString("published_at")),
                asset = asset,
            )
        }

        private fun publishedAt(raw: String): Long =
            runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrDefault(0L)
    }
}
