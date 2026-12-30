package com.geno1024.ai.mfbpa.game.campaign

import com.geno1024.ai.mfbpa.game.LevelData

object Campaign {
    val levels: List<LevelData> by lazy {
        island1Levels() + island2Levels() + island3Levels() + island4Levels() +
            branchALevels() + branchBLevels() + branchCLevels() +
            warpshipLevels()
    }

    val byId: Map<String, LevelData> by lazy { levels.associateBy { it.id } }

    fun get(id: String): LevelData? = byId[id]
}
