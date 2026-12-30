package com.geno1024.ai.mfbpa.update

import org.junit.Assert.assertEquals
import org.junit.Test

class MirrorTest {
    @Test
    fun `presets are exactly the four required in order`() {
        assertEquals(
            listOf("", "https://ghfast.top", "https://gh-proxy.com", "https://ghproxy.net"),
            Mirrors.PRESETS.map { it.prefix },
        )
    }

    @Test
    fun `wrap builds prefix proxy url cleanly`() {
        val url = "https://github.com/Geno1024-AIGC/mfbpa/releases/download/canary/mfbpa-0.1.2.3.abcdef12.apk"
        assertEquals(url, Mirrors.DIRECT.wrap(url))
        assertEquals("https://ghfast.top/$url", Mirrors.PRESETS[1].wrap(url))
        assertEquals("https://ghfast.top/$url", Mirror("custom", "https://ghfast.top/").wrap(url))
    }

    @Test
    fun `selected source comes first then presets deduplicated`() {
        val custom = Mirrors.candidates("https://my-proxy.example/")
        assertEquals("https://my-proxy.example", custom.first().prefix.trimEnd('/'))
        assertEquals(5, custom.size)

        val presetSelected = Mirrors.candidates("https://gh-proxy.com")
        assertEquals("https://gh-proxy.com", presetSelected.first().prefix)
        assertEquals(4, presetSelected.size)
        assertEquals(listOf("https://gh-proxy.com", "", "https://ghfast.top", "https://ghproxy.net"), presetSelected.map { it.prefix })
    }
}
