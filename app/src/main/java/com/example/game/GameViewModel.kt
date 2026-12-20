package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.GameScreenMode
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.data.VoidCraftDatabase
import com.example.game.data.WorldSaveRepository
import com.example.game.render.VoxelRenderer
import com.example.game.sim.GameSimulation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class HudDrawer {
    CRAFT, ISLAND, ALTAR, SETTINGS
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = VoidCraftDatabase.getInstance(application)
    private val repository = WorldSaveRepository(db.worldSaveDao())
    val audio = ProceduralAudioEngine()
    val input = InputState()
    val commands = CommandBus()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _screenMode = MutableStateFlow(GameScreenMode.LOADING)
    val screenMode: StateFlow<GameScreenMode> = _screenMode.asStateFlow()

    private val _activeDrawer = MutableStateFlow<HudDrawer?>(null)
    val activeDrawer: StateFlow<HudDrawer?> = _activeDrawer.asStateFlow()

    val simulation = GameSimulation(
        input = input,
        commands = commands,
        audio = audio,
        onHudUpdate = { snap -> _hud.value = snap },
        onRequestSave = { saveSnap ->
            viewModelScope.launch { repository.saveWorld(saveSnap) }
        },
        onRequestClearSave = {
            viewModelScope.launch { repository.clearAll() }
        },
    )

    val renderer = VoxelRenderer(simulation)

    init {
        viewModelScope.launch {
            val payload = repository.loadWorld()
            commands.post(GameCommand.LoadWorld(payload))
            _screenMode.value = GameScreenMode.TITLE
        }
    }

    fun startPlaying() {
        _activeDrawer.value = null
        _screenMode.value = GameScreenMode.PLAYING
        commands.post(GameCommand.StartPlaying)
    }

    fun startNewWorld() {
        _activeDrawer.value = null
        commands.post(GameCommand.NewWorld)
        _screenMode.value = GameScreenMode.PLAYING
        commands.post(GameCommand.StartPlaying)
    }

    fun openDrawer(drawer: HudDrawer?) {
        _activeDrawer.value = drawer
        val pauseSim = (drawer != null || _screenMode.value != GameScreenMode.PLAYING)
        input.simPaused = pauseSim
        if (pauseSim) input.clearActions()
    }

    fun toggleDrawer(drawer: HudDrawer) {
        if (_activeDrawer.value == drawer) openDrawer(null) else openDrawer(drawer)
    }

    fun togglePause() {
        when (_screenMode.value) {
            GameScreenMode.PLAYING -> {
                if (_activeDrawer.value != null) {
                    openDrawer(null)
                } else {
                    _screenMode.value = GameScreenMode.PAUSED
                    input.simPaused = true
                    input.clearActions()
                    commands.post(GameCommand.RequestSaveFlush)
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
