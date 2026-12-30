package com.geno1024.ai.mfbpa.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun `parses arbitrary base text without hardcoded 0_1 prefix`() {
        assertEquals("0.1", AppVersion.parse("0.1.12.34.abcdef12")!!.base)
        assertEquals("0.2", AppVersion.parse("0.2.12.34.abcdef12")!!.base)
        assertEquals("3.14", AppVersion.parse("Block Party 3.14.99.7.1234ABCD")!!.base)
    }

    @Test
    fun `sorts only by env, never base pack or sha`() {
        val olderEnvHigherBaseAndPack = AppVersion.parse("0.9.10.9999.ffffffff")!!
        val newerEnvLowerPack = AppVersion.parse("0.1.11.1.00000000")!!
        assertTrue(newerEnvLowerPack > olderEnvHigherBaseAndPack)
        assertEquals(0, AppVersion.parse("0.1.11.1.00000000")!!.compareTo(AppVersion.parse("9.9.11.77.deadbeef")!!))
        // Equality in env is what decides "same build" for updates.
        assertEquals(AppVersion.parse("0.1.11.1.00000000"), AppVersion.parse("0.2.11.88.deadbeef")!!)
        assertNotEquals("0.1.11.1.00000000", AppVersion.parse("0.2.11.88.deadbeef")!!.stamp)
    }

    @Test
    fun `parses inside apk asset name and debug versionName`() {
        assertEquals(37L, AppVersion.parse("mfbpa-0.1.37.7.82fdc33a.apk")!!.env)
        assertEquals(40L, AppVersion.parse("0.1.40.2.abcdef00-debug")!!.env)
    }

    @Test
    fun `rejects malformed stamps instead of guessing`() {
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse("1.2"))
        assertNull(AppVersion.parse("0.1.abc.2.abcdef12"))
        assertNull(AppVersion.parse("0.1.2.3.short"))
        assertNull(AppVersion.parse("版本 0.1"))
        assertNull(AppVersion.parse("99999999999999999999.99999999999999999999.1.abcdef12"))
    }
}
