package com.geno1024.ai.mfbpa.update

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseInfoTest {
    private fun release(
        name: String,
        tag: String = "canary",
        prerelease: Boolean = true,
        assetName: String = "mfbpa-0.1.10.2.abcdef12.apk",
        includeApk: Boolean = true,
        draft: Boolean = false,
    ): JSONObject = JSONObject()
        .put("name", name)
        .put("tag_name", tag)
        .put("body", "notes `x`")
        .put("prerelease", prerelease)
        .put("draft", draft)
        .put(
            "assets",
            JSONArray().apply {
                put(JSONObject().put("name", "sources.zip").put("browser_download_url", "https://example.com/s.zip").put("size", 10))
                if (includeApk) {
                    put(JSONObject().put("name", assetName).put("browser_download_url", "https://github.com/x/y/releases/download/$tag/$assetName").put("size", 12345))
                }
            },
        )

    @Test
    fun `version read from name then tag_name then apk asset name`() {
        val fromName = ReleaseInfo.parseList(JSONArray().put(
            release("Block Party 0.1.50.1.11111111", tag = "v0.1.99.1.22222222", assetName = "mfbpa-0.1.88.1.33333333.apk"),
        ).toString())
        assertEquals(50L, fromName.single().version.env)

        val fromTag = ReleaseInfo.parseList(JSONArray().put(
            release("Nightly build", tag = "v0.1.60.1.11111111", assetName = "mfbpa-0.1.88.1.33333333.apk"),
        ).toString())
        assertEquals(60L, fromTag.single().version.env)

        val fromAsset = ReleaseInfo.parseList(JSONArray().put(
            release("Nightly build", tag = "canary", assetName = "mfbpa-0.1.70.5.abcdef12.apk"),
        ).toString())
        assertEquals(70L, fromAsset.single().version.env)
    }

    @Test
    fun `skips releases without apk, drafts and wrong channel`() {
        val list = JSONArray()
            .put(release("Block Party 0.1.99.1.aaaaaaaa", includeApk = false))
            .put(release("Block Party 0.1.98.1.aaaaaaaa", draft = true))
            .put(release("Block Party 0.1.97.1.aaaaaaaa", prerelease = false))
            .put(release("Block Party 0.1.10.1.aaaaaaaa", prerelease = true))

        val canary = ReleaseInfo.parseList(list.toString(), prerelease = true)
        assertEquals(listOf(10L), canary.map { it.version.env })

        val stable = ReleaseInfo.parseList(list.toString(), prerelease = false)
        assertEquals(listOf(97L), stable.map { it.version.env })
    }

    @Test
    fun `unreadable version is explicit VERSION error, never treated as newer`() {
        val broken = JSONArray().put(
            release("no version here", tag = "also-no-version", assetName = "block-party-latest.apk"),
        ).toString()
        val error = assertThrows(UpdateException::class.java) {
            ReleaseInfo.parseList(broken, prerelease = true)
        }
        assertEquals(UpdateError.VERSION, error.error)
    }

    @Test
    fun `env only decides max candidate, not pack or base`() {
        val list = JSONArray()
            .put(release("0.9.100.5.aaaaaaaa", assetName = "a-0.9.100.5.aaaaaaaa.apk"))
            .put(release("0.1.101.1.bbbbbbbb", assetName = "b-0.1.101.1.bbbbbbbb.apk"))
            .put(release("0.3.101.99.cccccccc", assetName = "c-0.3.101.99.cccccccc.apk"))
        val candidates = ReleaseInfo.parseList(list.toString(), prerelease = true)
        assertEquals(101L, candidates.maxBy { it.version.env }.version.env)
        assertTrue(candidates.all { it.asset.name.endsWith(".apk") })
    }
}
