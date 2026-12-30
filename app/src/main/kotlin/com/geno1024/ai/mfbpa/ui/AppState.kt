package com.geno1024.ai.mfbpa.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.geno1024.ai.mfbpa.data.GameSettings
import com.geno1024.ai.mfbpa.data.ProgressRepository
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.ProgressData
import com.geno1024.ai.mfbpa.game.campaign.Campaign

enum class Screen { HOME, MAP, PLAY, SETTINGS, EDITOR, LIBRARY }

/** Bridges physical keyboard / D-pad key events from MainActivity to the active screen. */
class KeyboardBridge {
    var handler: ((keyCode: Int, isDown: Boolean, repeatCount: Int) -> Boolean)? = null
}

class AppState(initialSettings: GameSettings, initialProgress: ProgressData) {
    var screen by mutableStateOf(Screen.HOME)
    var settings by mutableStateOf(initialSettings)
        private set
    var progress by mutableStateOf(initialProgress)
        private set

    var currentLevel by mutableStateOf<LevelData?>(null)
        private set
    var currentIsCampaign by mutableStateOf(true)
        private set
    var playtestFromEditor by mutableStateOf(false)
        private set

    var editorDraft by mutableStateOf(EditorTemplates.blankDraft())

    fun updateSettings(s: GameSettings) {
        settings = s
    }

    fun updateProgress(p: ProgressData) {
        progress = p
    }

    fun effectiveUnlocked(): Set<String> =
        ProgressRepository.effectiveUnlocked(progress, settings.freeSelectUnlocked)

    fun launchCampaignUnchecked(id: String): Boolean {
        val level = Campaign.get(id) ?: return false
        currentLevel = level
        currentIsCampaign = true
        playtestFromEditor = false
        screen = Screen.PLAY
        return true
    }

    fun launchCustom(level: LevelData, fromEditor: Boolean) {
        currentLevel = level
        currentIsCampaign = false
        playtestFromEditor = fromEditor
        screen = Screen.PLAY
    }

    fun openEditor(draft: LevelData) {
        editorDraft = draft
        screen = Screen.EDITOR
    }
}
