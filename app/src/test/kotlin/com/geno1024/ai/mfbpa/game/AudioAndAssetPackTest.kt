package com.geno1024.ai.mfbpa.game

import com.geno1024.ai.mfbpa.game.audio.ChipSynth
import com.geno1024.ai.mfbpa.game.audio.SfxLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioAndAssetPackTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `wav encoder writes valid RIFF PCM16 mono header and exact byte count`() {
        val pcm = shortArrayOf(0, 1000, -1000, Short.MAX_VALUE.toInt().toShort(), Short.MIN_VALUE)
        val bytes = ChipSynth.toWavBytes(pcm, 22050)
        assertEquals(44 + pcm.size * 2, bytes.size)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val tag4 = ByteArray(4)
        buf.get(tag4)
        assertEquals("RIFF", String(tag4))
        assertEquals(36 + pcm.size * 2, buf.getInt())
        val wave = ByteArray(4)
        buf.get(wave)
        assertEquals("WAVE", String(wave))
        val fmt = ByteArray(4)
        buf.get(fmt)
        assertEquals("fmt ", String(fmt))
        assertEquals(16, buf.getInt())
        assertEquals(1.toShort(), buf.getShort()) // PCM
        assertEquals(1.toShort(), buf.getShort()) // mono
        assertEquals(22050, buf.getInt())
        assertEquals(44100, buf.getInt())
        assertEquals(2.toShort(), buf.getShort())
        assertEquals(16.toShort(), buf.getShort())
        buf.get(fmt)
        assertEquals("data", String(fmt))
        assertEquals(pcm.size * 2, buf.getInt())
        assertEquals(pcm[0], buf.getShort())
        assertEquals(pcm[1], buf.getShort())
        assertEquals(pcm[2], buf.getShort())
    }

    @Test
    fun `all SFX synthesize non-silent bounded PCM`() {
        assertEquals(SfxLibrary.sfxNames.toSet().size, SfxLibrary.sfxNames.size)
        for (name in SfxLibrary.sfxNames) {
            val pcm = SfxLibrary.synthSfx(name)
            assertTrue("SFX $name too short", pcm.size > ChipSynth.SAMPLE_RATE / 40)
            assertTrue("SFX $name unreasonably long (${pcm.size} samples)", pcm.size < ChipSynth.SAMPLE_RATE * 6)
            val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("SFX $name is silent", peak > 1000)
        }
        // Unknown name returns safe tiny buffer rather than throwing.
        assertTrue(SfxLibrary.synthSfx("nonexistent").isNotEmpty())
    }

    @Test
    fun `all six theme BGMs synthesize multi-second loops`() {
        assertEquals(6, SfxLibrary.bgmNames.size)
        for (theme in Theme.entries) {
            val pcm = SfxLibrary.synthBgm(theme)
            assertTrue("BGM ${theme.name} shorter than 3s", pcm.size >= ChipSynth.SAMPLE_RATE * 3)
            val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("BGM ${theme.name} silent", peak > 1000)
        }
    }

    @Test
    fun `asset pack naming sets are unique and documented in README`() {
        assertEquals(AssetPackOverride.supportedImageNames.toSet().size, AssetPackOverride.supportedImageNames.size)
        assertEquals(AssetPackOverride.supportedAudioNames.toSet().size, AssetPackOverride.supportedAudioNames.size)
        for (name in SfxLibrary.sfxNames + SfxLibrary.bgmNames) {
            assertTrue("audio name $name missing", name in AssetPackOverride.supportedAudioNames)
        }
        for (name in AssetPackOverride.supportedImageNames) {
            assertTrue("README missing image $name", AssetPackOverride.README_TEXT.contains("$name.png"))
        }
        for (name in AssetPackOverride.supportedAudioNames) {
            assertTrue("README missing audio $name", AssetPackOverride.README_TEXT.contains("$name.ogg"))
        }
        assertTrue(AssetPackOverride.instructionsZh("/some/dir").contains("/some/dir"))
    }

    @Test
    fun `asset pack file lookup prefers ogg and blocks path traversal`() {
        val dir = tmp.newFolder("pack")
        assertNull(AssetPackOverride.imageFile(dir, "wood"))
        assertNull(AssetPackOverride.audioFile(dir, "coin"))
        assertNull(AssetPackOverride.imageFile(null, "wood"))

        val png = java.io.File(dir, "wood.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        assertEquals(png, AssetPackOverride.imageFile(dir, "wood"))

        val wav = java.io.File(dir, "coin.wav").apply { writeBytes(byteArrayOf(1)) }
        assertEquals(wav, AssetPackOverride.audioFile(dir, "coin"))
        val ogg = java.io.File(dir, "coin.ogg").apply { writeBytes(byteArrayOf(1)) }
        assertEquals("ogg preferred over wav", ogg, AssetPackOverride.audioFile(dir, "coin"))

        // Traversal strings are stripped to a bare filename inside dir only.
        assertEquals("wood", AssetPackOverride.sanitizeName("../wood"))
        assertNull(AssetPackOverride.imageFile(dir, "../outside"))
        assertTrue(AssetPackOverride.sanitizeName("a".repeat(100)).length <= 48)

        assertNotNull(AssetPackOverride.presentSummary(dir))
        val (imgs, auds) = AssetPackOverride.presentSummary(dir)
        assertEquals(listOf("wood"), imgs)
        assertEquals(listOf("coin"), auds)
    }
}
