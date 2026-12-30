package com.geno1024.ai.mfbpa.update

/**
 * Prefix proxy for file downloads (`<prefix>/https://github.com/...`).
 * Only APK bytes may travel through mirrors; release metadata always comes
 * straight from api.github.com.
 */
data class Mirror(
    val label: String,
    val prefix: String,
) {
    fun wrap(url: String): String =
        if (prefix.isBlank()) url else prefix.trim().trimEnd('/') + "/" + url.trimStart('/')
}

object Mirrors {
    val DIRECT = Mirror("GitHub 直连", "")

    /** Fixed four presets in the exact order required by RULES/VERSION.md §4. */
    val PRESETS: List<Mirror> = listOf(
        DIRECT,
        Mirror("ghfast.top", "https://ghfast.top"),
        Mirror("gh-proxy.com", "https://gh-proxy.com"),
        Mirror("ghproxy.net", "https://ghproxy.net"),
    )

    fun resolve(prefix: String): Mirror {
        val trimmed = prefix.trim().trimEnd('/')
        PRESETS.firstOrNull { it.prefix.trimEnd('/') == trimmed }?.let { return it }
        return Mirror("自定义镜像", trimmed)
    }

    /** Selected source first, then the presets in fixed order, deduplicated. */
    fun candidates(selectedPrefix: String): List<Mirror> = buildList {
        add(resolve(selectedPrefix))
        addAll(PRESETS)
    }.distinctBy { it.prefix.trimEnd('/') }
}
