package com.example.game

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.GameScreenMode
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.TouchSettings
import com.example.game.core.TouchSettingsStore
import com.example.game.core.WorldMode
import com.example.game.data.ExternalBackupManager
import com.example.game.data.ExternalBackupUiState
import com.example.game.data.VoidCraftDatabase
import com.example.game.data.WorldSaveRepository
import com.example.game.render.VoxelRenderer
import com.example.game.sim.GameSimulation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class HudDrawer {
    CRAFT, WORKBENCH, FURNACE, ISLAND, ALTAR, SETTINGS, CHEST, SIGN
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = VoidCraftDatabase.getInstance(application)
    private val repository = WorldSaveRepository(db.worldSaveDao())
    private val externalBackupManager = ExternalBackupManager(application)
    private val touchStore = TouchSettingsStore(application)
    val audio = ProceduralAudioEngine()
    val input = InputState()
    val commands = CommandBus()

    private val _touchSettings = MutableStateFlow(touchStore.load())
    val touchSettings: StateFlow<TouchSettings> = _touchSettings.asStateFlow()

    private val _customizingControls = MutableStateFlow(false)
    val customizingControls: StateFlow<Boolean> = _customizingControls.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _screenMode = MutableStateFlow(GameScreenMode.LOADING)
    val screenMode: StateFlow<GameScreenMode> = _screenMode.asStateFlow()

    private val _activeDrawer = MutableStateFlow<HudDrawer?>(null)
    val activeDrawer: StateFlow<HudDrawer?> = _activeDrawer.asStateFlow()

    private val _externalBackup = MutableStateFlow(externalBackupManager.initialState())
    val externalBackup: StateFlow<ExternalBackupUiState> = _externalBackup.asStateFlow()

    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    @Volatile
    private var pendingForceExternalBackup = false

    val simulation = GameSimulation(
        input = input,
        commands = commands,
        audio = audio,
        onHudUpdate = { snap -> _hud.value = snap },
        onRequestSave = { saveSnap ->
            val forceExternal = pendingForceExternalBackup
            pendingForceExternalBackup = false
            persistenceScope.launch {
                saveMutex.withLock {
                    repository.saveWorld(saveSnap)
                    if (forceExternal || externalBackupManager.shouldAutoMirror()) {
                        externalBackupManager.writeBackup(saveSnap).fold(
                            onSuccess = { summary ->
                                _externalBackup.value = externalBackupManager.currentState(
                                    remoteSummary = summary,
                                    statusMessage = if (forceExternal) {
                                        "Backed up world (${summary.blocksMined} breaks)"
                                    } else {
                                        _externalBackup.value.statusMessage
                                    },
                                )
                            },
                            onFailure = { err ->
                                if (forceExternal) {
                                    _externalBackup.value = externalBackupManager.currentState(
                                        remoteSummary = _externalBackup.value.remoteBackupSummary,
                                        statusMessage = err.message ?: "External backup failed",
                                    )
                                }
                            },
                        )
                    }
                }
            }
        },
        onRequestClearSave = {
            persistenceScope.launch {
                saveMutex.withLock { repository.clearAll() }
            }
        },
        onRequestOpenCraft = {
            viewModelScope.launch { openDrawer(HudDrawer.WORKBENCH) }
        },
        onRequestOpenFurnace = {
            viewModelScope.launch { openDrawer(HudDrawer.FURNACE) }
        },
        onRequestOpenChest = {
            viewModelScope.launch { openDrawer(HudDrawer.CHEST) }
        },
        onRequestOpenSign = {
            viewModelScope.launch { openDrawer(HudDrawer.SIGN) }
        },
    )

    val renderer = VoxelRenderer(simulation)

    init {
        syncTouchSettingsToEngine(_touchSettings.value, emitCommand = false)
        viewModelScope.launch(Dispatchers.Default) {
            renderer.prewarmAtlas()
        }
        viewModelScope.launch(Dispatchers.IO) {
            _externalBackup.value = externalBackupManager.refreshState()
        }
        viewModelScope.launch {
            val payload = repository.loadWorld()
            commands.post(GameCommand.LoadWorld(payload))
            syncTouchSettingsToEngine(_touchSettings.value, emitCommand = true)
            _screenMode.value = GameScreenMode.TITLE
        }
    }

    fun onBackupFolderSelected(uri: Uri) {
        _externalBackup.value = _externalBackup.value.copy(isBusy = true, statusMessage = null)
        persistenceScope.launch {
            val state = saveMutex.withLock {
                externalBackupManager.linkFolder(uri)
            }
            _externalBackup.value = state
            if (!state.hasBackupFile && _hud.value.hasExistingSave && state.autoMirror) {
                backupNowToExternalFolder()
            }
        }
    }

    fun unlinkBackupFolder() {
        persistenceScope.launch {
            val state = saveMutex.withLock {
                externalBackupManager.unlinkFolder()
            }
            _externalBackup.value = state
        }
    }

    fun setExternalAutoMirror(enabled: Boolean) {
        persistenceScope.launch {
            val state = saveMutex.withLock {
                externalBackupManager.setAutoMirror(enabled)
            }
            _externalBackup.value = state
        }
    }

    fun backupNowToExternalFolder() {
        if (!_externalBackup.value.isLinked) return
        _externalBackup.value = _externalBackup.value.copy(isBusy = true, statusMessage = null)
        pendingForceExternalBackup = true
        commands.post(GameCommand.RequestSaveFlush)
    }

    fun restoreFromExternalFolder() {
        if (!_externalBackup.value.isLinked) return
        _externalBackup.value = _externalBackup.value.copy(isBusy = true, statusMessage = null)
        persistenceScope.launch {
            val result = saveMutex.withLock {
                externalBackupManager.readBackup().also { res ->
                    res.onSuccess { decoded ->
                        repository.saveWorld(decoded.snapshot)
                    }
                }
            }
            result.fold(
                onSuccess = { decoded ->
                    commands.post(GameCommand.LoadWorld(decoded.payload))
                    _externalBackup.value = externalBackupManager.currentState(
                        remoteSummary = decoded.summary,
                        statusMessage = "Restored P${decoded.summary.phaseIndex + 1} ${decoded.summary.phaseName} (${decoded.summary.blocksMined} breaks)",
                    )
                },
                onFailure = { err ->
                    _externalBackup.value = externalBackupManager.currentState(
                        remoteSummary = _externalBackup.value.remoteBackupSummary,
                        statusMessage = err.message ?: "Restore failed",
                    )
                },
            )
        }
    }

    fun updateTouchSettings(settings: TouchSettings) {
        _touchSettings.value = settings
        touchStore.save(settings)
        syncTouchSettingsToEngine(settings, emitCommand = true)
    }

    fun openCustomizeControls(open: Boolean) {
        _customizingControls.value = open
        if (open) {
            _activeDrawer.value = null
            input.simPaused = true
            input.clearActions()
        } else {
            val pauseSim = (_activeDrawer.value != null || _screenMode.value != GameScreenMode.PLAYING)
            input.simPaused = pauseSim
        }
    }

    private fun syncTouchSettingsToEngine(s: TouchSettings, emitCommand: Boolean) {
        input.controlMode = s.controlMode
        input.splitControls = s.splitControls
        input.invertYAxis = s.invertYAxis
        input.sprintUsingJoystick = s.sprintUsingJoystick
        if (emitCommand) {
            val cur = _hud.value
            commands.post(
                GameCommand.UpdateSettings(
                    lookSensitivity = s.lookSensitivityMultiplier(),
                    fov = cur.fov,
                    soundEnabled = cur.soundEnabled,
                    showFps = cur.showFps,
                    autoJump = s.autoJump,
                )
            )
        }
    }

    fun startPlaying() {
        _activeDrawer.value = null
        _screenMode.value = GameScreenMode.PLAYING
        commands.post(GameCommand.StartPlaying)
    }

    fun startNewWorld(mode: WorldMode = WorldMode.CLASSIC) {
        _activeDrawer.value = null
        commands.post(GameCommand.NewWorld(mode))
        _screenMode.value = GameScreenMode.PLAYING
        commands.post(GameCommand.StartPlaying)
    }

    fun openDrawer(drawer: HudDrawer?) {
        val prev = _activeDrawer.value
        if (drawer == null && (prev == HudDrawer.CHEST || prev == HudDrawer.SIGN)) {
            commands.post(GameCommand.CloseInteractiveModal)
        }
        _activeDrawer.value = drawer
        input.inFurnaceDrawer = (drawer == HudDrawer.FURNACE)
        val pauseSim = (drawer != null || _screenMode.value != GameScreenMode.PLAYING)
        input.simPaused = pauseSim
        if (pauseSim) input.clearActions()
    }

    fun toggleDrawer(drawer: HudDrawer) {
        if (_activeDrawer.value == drawer) openDrawer(null) else openDrawer(drawer)
    }

    fun togglePause(flushSave: Boolean = true) {
        when (_screenMode.value) {
            GameScreenMode.PLAYING -> {
                if (_activeDrawer.value != null) {
                    openDrawer(null)
                } else {
                    _screenMode.value = GameScreenMode.PAUSED
                    input.simPaused = true
                    input.clearActions()
                    if (flushSave) {
                        commands.post(GameCommand.RequestSaveFlush)
                    }
                }
            }
            GameScreenMode.PAUSED -> {
                _screenMode.value = GameScreenMode.PLAYING
                input.simPaused = false
            }
            else -> Unit
        }
    }

    fun returnToTitle() {
        _activeDrawer.value = null
        _screenMode.value = GameScreenMode.TITLE
        commands.post(GameCommand.ReturnToTitle)
    }

    fun flushSave() {
        commands.post(GameCommand.RequestSaveFlush)
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }
}
