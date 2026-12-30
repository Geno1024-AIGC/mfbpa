package com.geno1024.ai.mfbpa

import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geno1024.ai.mfbpa.data.CustomLevelStore
import com.geno1024.ai.mfbpa.data.ProgressRepository
import com.geno1024.ai.mfbpa.data.SettingsRepository
import com.geno1024.ai.mfbpa.game.LevelData
import com.geno1024.ai.mfbpa.game.audio.SoundEngine
import com.geno1024.ai.mfbpa.ui.AppState
import com.geno1024.ai.mfbpa.ui.CustomLibraryScreen
import com.geno1024.ai.mfbpa.ui.EditorScreen
import com.geno1024.ai.mfbpa.ui.EditorTemplates
import com.geno1024.ai.mfbpa.ui.GameplayScreen
import com.geno1024.ai.mfbpa.ui.HomeScreen
import com.geno1024.ai.mfbpa.ui.KeyboardBridge
import com.geno1024.ai.mfbpa.ui.Screen
import com.geno1024.ai.mfbpa.ui.SettingsScreen
import com.geno1024.ai.mfbpa.ui.WorldMapScreen
import com.geno1024.ai.mfbpa.ui.theme.BlockPartyTheme
import com.geno1024.ai.mfbpa.update.UpdateState
import com.geno1024.ai.mfbpa.update.UpdateViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var settingsRepo: SettingsRepository
    private lateinit var progressRepo: ProgressRepository
    private lateinit var customStore: CustomLevelStore
    private lateinit var soundEngine: SoundEngine
    private val keyboardBridge = KeyboardBridge()

    @Volatile
    private var updateViewModelRef: UpdateViewModel? = null

    private val overrideDir: File
        get() = File(getExternalFilesDir(null) ?: filesDir, "asset-pack")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        applyImmersive()

        settingsRepo = SettingsRepository(applicationContext)
        progressRepo = ProgressRepository(applicationContext)
        customStore = CustomLevelStore(applicationContext)
        soundEngine = SoundEngine(applicationContext)

        val initialSettings = settingsRepo.load()
        soundEngine.musicEnabled = initialSettings.musicEnabled
        soundEngine.sfxEnabled = initialSettings.sfxEnabled
        soundEngine.setOverrideDir(if (initialSettings.assetPackEnabled) overrideDir else null)

        setContent {
            BlockPartyTheme {
                val appState = remember {
                    AppState(settingsRepo.load(), progressRepo.snapshot())
                }
                val updateViewModel: UpdateViewModel = viewModel()
                SideEffect { updateViewModelRef = updateViewModel }

                var editorFromLibrary by remember { mutableStateOf(false) }
                var editorStoredId by remember { mutableStateOf<String?>(null) }
                var libraryRevision by remember { mutableIntStateOf(0) }

                val view = LocalView.current
                DisposableEffect(appState.screen) {
                    val keepOn = appState.screen == Screen.PLAY
                    if (keepOn) view.keepScreenOn = true else view.keepScreenOn = false
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    applyImmersive()
                    onDispose { }
                }

                fun persistSettings(next: com.geno1024.ai.mfbpa.data.GameSettings) {
                    settingsRepo.save(next)
                    appState.updateSettings(next)
                    soundEngine.musicEnabled = next.musicEnabled
                    soundEngine.sfxEnabled = next.sfxEnabled
                    soundEngine.setOverrideDir(if (next.assetPackEnabled) overrideDir else null)
                }

                fun launchCampaign(id: String) {
                    val unlocked = appState.effectiveUnlocked()
                    if (id !in unlocked) return
                    if (appState.progress.lastPlayedNode != id || appState.progress.cursorNode != id) {
                        appState.updateProgress(progressRepo.mutate {
                            it.lastPlayedNode = id
                            it.cursorNode = id
                        })
                    }
                    appState.launchCampaignUnchecked(id)
                }

                Box(Modifier.fillMaxSize()) {
                    when (appState.screen) {
                        Screen.HOME -> {
                            val badgeVisible by updateViewModel.badgeVisible.collectAsStateWithLifecycle()
                            val updateState by updateViewModel.state.collectAsStateWithLifecycle()
                            val customCount = remember(appState.screen, libraryRevision) { customStore.list().size }
                            val badgeText = (updateState as? UpdateState.Available)?.let { "发现新版本 ${it.release.version.stamp}" }
                                ?: "有新版本可用"
                            HomeScreen(
                                progress = appState.progress,
                                effectiveUnlocked = appState.effectiveUnlocked(),
                                installedVersion = updateViewModel.installedVersionName(),
                                updateBadgeVisible = badgeVisible,
                                updateBadgeText = badgeText,
                                customCount = customCount,
                                keyboardBridge = keyboardBridge,
                                onOpenMap = {
                                    appState.screen = Screen.MAP
                                    applyImmersive()
                                },
                                onContinueLast = {
                                    val lastId = appState.progress.lastPlayedNode
                                    if (lastId in appState.effectiveUnlocked()) {
                                        launchCampaign(lastId)
                                    } else {
                                        appState.screen = Screen.MAP
                                    }
                                },
                                onOpenEditorNew = {
                                    editorFromLibrary = false
                                    editorStoredId = null
                                    val newId = customStore.uniqueId("my_level").take(24)
                                    appState.openEditor(EditorTemplates.blankDraft().copy(id = newId))
                                },
                                onOpenLibrary = {
                                    libraryRevision++
                                    appState.screen = Screen.LIBRARY
                                },
                                onOpenSettings = { appState.screen = Screen.SETTINGS },
                            )
                        }

                        Screen.MAP -> {
                            WorldMapScreen(
                                progress = appState.progress,
                                effectiveUnlocked = appState.effectiveUnlocked(),
                                freeSelectActive = appState.settings.freeSelectUnlocked,
                                keyboardBridge = keyboardBridge,
                                onSelectCursor = { id ->
                                    if (appState.progress.cursorNode != id) {
                                        appState.updateProgress(progressRepo.mutate { it.cursorNode = id })
                                    }
                                },
                                onLaunchLevel = { id -> launchCampaign(id) },
                                onBack = { appState.screen = Screen.HOME },
                            )
                        }

                        Screen.PLAY -> {
                            val level = appState.currentLevel
                            if (level != null) {
                                GameplayScreen(
                                    level = level,
                                    isCampaign = appState.currentIsCampaign,
                                    playtestFromEditor = appState.playtestFromEditor,
                                    settings = appState.settings,
                                    progress = appState.progress,
                                    progressRepo = progressRepo,
                                    soundEngine = soundEngine,
                                    keyboardBridge = keyboardBridge,
                                    overrideDir = overrideDir,
                                    onSettingsChanged = { persistSettings(it) },
                                    onProgressChanged = { appState.updateProgress(it) },
                                    onLaunchCampaign = { nextId -> launchCampaign(nextId) },
                                    onLeaveToMap = { appState.screen = Screen.MAP },
                                    onLeaveToLibrary = {
                                        libraryRevision++
                                        appState.screen = Screen.LIBRARY
                                    },
                                    onBackToEditor = {
                                        appState.screen = Screen.EDITOR
                                    },
                                )
                            } else {
                                appState.screen = Screen.HOME
                            }
                        }

                        Screen.SETTINGS -> {
                            SettingsScreen(
                                settings = appState.settings,
                                onSettingsChanged = { persistSettings(it) },
                                overrideDir = overrideDir,
                                onRefreshAssets = {
                                    soundEngine.refreshOverrides()
                                },
                                onResetProgress = {
                                    appState.updateProgress(progressRepo.reset())
                                },
                                updateViewModel = updateViewModel,
                                keyboardBridge = keyboardBridge,
                                onBack = { appState.screen = Screen.HOME },
                            )
                        }

                        Screen.LIBRARY -> {
                            CustomLibraryScreen(
                                store = customStore,
                                keyboardBridge = keyboardBridge,
                                onPlay = { lv -> appState.launchCustom(lv, fromEditor = false) },
                                onEdit = { lv, storedId ->
                                    editorFromLibrary = true
                                    editorStoredId = storedId
                                    appState.openEditor(lv)
                                },
                                onBack = { appState.screen = Screen.HOME },
                            )
                        }

                        Screen.EDITOR -> {
                            EditorScreen(
                                initialDraft = appState.editorDraft,
                                originalStoredId = editorStoredId,
                                store = customStore,
                                keyboardBridge = keyboardBridge,
                                onDraftPersisted = { saved ->
                                    appState.editorDraft = saved
                                    libraryRevision++
                                },
                                onPlaytest = { draft ->
                                    appState.editorDraft = draft
                                    appState.launchCustom(draft, fromEditor = true)
                                },
                                onBack = {
                                    appState.screen = if (editorFromLibrary) Screen.LIBRARY else Screen.HOME
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersive()
        if (::soundEngine.isInitialized) soundEngine.onHostResume()
        updateViewModelRef?.onHostResumed()
    }

    override fun onPause() {
        if (::soundEngine.isInitialized) soundEngine.onHostPause()
        super.onPause()
    }

    override fun onDestroy() {
        if (::soundEngine.isInitialized) soundEngine.release()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyImmersive()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyboardBridge.handler?.invoke(keyCode, true, event?.repeatCount ?: 0) == true) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyboardBridge.handler?.invoke(keyCode, false, 0) == true) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun applyImmersive() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
