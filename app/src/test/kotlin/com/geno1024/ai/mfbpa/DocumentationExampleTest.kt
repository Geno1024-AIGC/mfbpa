package com.geno1024.ai.mfbpa

import com.geno1024.ai.mfbpa.game.FrameInput
import com.geno1024.ai.mfbpa.game.GameEngine
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DocumentationExampleTest {
    @Test
    fun `README json snippet parses validates and runs`() {
        val readme = File("../README.md").readText(Charsets.UTF_8)
        val start = readme.indexOf("```json\n")
        assertTrue("README must contain a json code block", start >= 0)
        val bodyStart = start + "```json\n".length
        val end = readme.indexOf("\n```", bodyStart)
        assertTrue(end > bodyStart)
        val json = readme.substring(bodyStart, end)

        val level = LevelData.fromJson(json)
        assertTrue(level.validate().toString(), level.validate().isEmpty())
        val engine = GameEngine(level)
        repeat(60) { engine.tick(FrameInput()) }
        assertEquals(Status.PLAYING, engine.status)
    }
}
