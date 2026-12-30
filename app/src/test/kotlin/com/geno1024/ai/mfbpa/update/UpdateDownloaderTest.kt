package com.geno1024.ai.mfbpa.update

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

class UpdateDownloaderTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val downloader = UpdateDownloader()

    @Test
    fun `asset name whitelist allows safe names and rejects traversal`() {
        assertEquals("mfbpa-0.1.1.1.abcdef12.apk", downloader.safeAssetName("mfbpa-0.1.1.1.abcdef12.apk"))
        assertEquals("mfbpa-update.apk", downloader.safeAssetName("../../evil.apk"))
        assertEquals("mfbpa-update.apk", downloader.safeAssetName("my app.apk"))
        assertEquals("mfbpa-update.apk", downloader.safeAssetName("中文.apk"))
        assertEquals("mfbpa-update.apk", downloader.safeAssetName("archive.zip"))
        assertEquals("mfbpa-update.apk", downloader.safeAssetName("archive.APK"))
        val exact128 = "a".repeat(124) + ".apk"
        assertEquals(128, exact128.length)
        assertEquals(exact128, downloader.safeAssetName(exact128))
        assertEquals("mfbpa-update.apk", downloader.safeAssetName("a".repeat(125) + ".apk"))
    }

    @Test
    fun `valid stream atomically replaces part file`() {
        val dir = tmp.newFolder("update")
        val target = File(dir, "mfbpa-0.1.1.1.abcdef12.apk")
        val bytes = byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4, 5, 6)
        val progress = mutableListOf<Int>()

        val out = downloader.writeAtomically(ByteArrayInputStream(bytes), target, bytes.size.toLong()) {
            progress.add(it)
        }

        assertEquals(target, out)
        assertTrue(target.exists())
        assertFalse(File(dir, target.name + ".part").exists())
        assertArrayEquals(bytes, target.readBytes())
        assertEquals(100, progress.last())
    }

    @Test
    fun `length mismatch deletes part and never produces target`() {
        val dir = tmp.newFolder("update")
        val target = File(dir, "ok.apk")
        val error = assertThrows(UpdateException::class.java) {
            downloader.writeAtomically(ByteArrayInputStream(byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 1)), target, 99L) {}
        }
        assertEquals(UpdateError.DOWNLOAD, error.error)
        assertFalse(target.exists())
        assertFalse(File(dir, target.name + ".part").exists())
    }

    @Test
    fun `non zip payload is rejected even if length matches`() {
        val dir = tmp.newFolder("update")
        val target = File(dir, "ok.apk")
        assertThrows(UpdateException::class.java) {
            downloader.writeAtomically(ByteArrayInputStream("hello world".toByteArray()), target, 11L) {}
        }
        assertFalse(target.exists())
        assertFalse(File(dir, target.name + ".part").exists())
    }
}
