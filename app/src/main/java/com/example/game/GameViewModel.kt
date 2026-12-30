package com.example.game

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BossProgressRecord
import com.example.game.core.CDDA_TIER5_SAVE_VERSION
import com.example.game.core.CddaCharacterBuild
import com.example.game.core.CddaCharacterCreatorTarget
import com.example.game.core.CddaCharacterSummary
import com.example.game.core.CddaLockSystem
import com.example.game.core.ChestSlotSave
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.GameScreenMode
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PassiveAnimalSave
import com.example.game.core.TouchSettings
import com.example.game.core.TouchSettingsStore
import com.example.game.core.TraditionalWorldGenerator
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.core.WorldNameGenerator
import com.example.game.core.WorldSeedCodec
import com.example.game.core.WorldSlotSummary
import com.example.game.data.ExternalBackupManager
import com.example.game.data.ExternalBackupUiState
import com.example.game.data.VoidCraftDatabase
import com.example.game.data.WorldSaveRepository
import com.example.game.render.VoxelRenderer
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import com.example.game.sim.RedstoneAndUtilitySystem
import java.security.SecureRandom
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class HudDrawer {
    CRAFT, WORKBENCH, FURNACE, BIOMES, ALTAR, SETTINGS, CHEST, SIGN, SKILLS, MEDICAL, LOG_VICINITY
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = VoidCraftDatabase.getInstance(application)
    private val repository = WorldSaveRepository(db.worldSaveDao())
    private val externalBackupManager = ExternalBackupManager(application)
    private val touchStore = TouchSettingsStore(application)
    private val slotIdRng = SecureRandom()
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

    private val _worldGenStatus = MutableStateFlow<String?>(null)
    val worldGenStatus: StateFlow<String?> = _worldGenStatus.asStateFlow()

    private val _pendingCharacterCreator = MutableStateFlow<CddaCharacterCreatorTarget?>(null)
    val pendingCharacterCreator: StateFlow<CddaCharacterCreatorTarget?> = _pendingCharacterCreator.asStateFlow()

    private val _legacySaveNotice = MutableStateFlow<String?>(null)
    val legacySaveNotice: StateFlow<String?> = _legacySaveNotice.asStateFlow()

    val cddaCharactersBySlot: StateFlow<Map<String, List<CddaCharacterSummary>>> =
        combine(repository.charactersFlow, _legacySaveNotice) { entities, _ ->
            with(repository) {
                entities.map { it.toSummary() }
                    .groupBy { it.slotId }
                    .mapValues { (_, list) ->
                        list.sortedWith(
                            compareByDescending<CddaCharacterSummary> { it.isActiveInWorld }
                                .thenByDescending { it.isAlive }
                                .thenByDescending { it.lastPlayedAtMs },
                        )
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _worldUnlockCounts = MutableStateFlow<Map<String, Int>>(emptyMap())

    private fun refreshWorldUnlockCounts(entities: List<com.example.game.data.WorldSlotEntity>) {
        val cddaSlots = entities.filter { it.worldModeName == WorldMode.TIME_FREEZE_DEBUG.name }
        if (cddaSlots.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val map = HashMap<String, Int>(cddaSlots.size)
            for (entity in cddaSlots) {
                map[entity.slotId] = repository.getWorldUnlocksForSlot(entity.slotId).totalCount()
            }
            _worldUnlockCounts.value = map
        }
    }

    val worldSlots: StateFlow<List<WorldSlotSummary>> = combine(
        repository.slotsFlow,
        repository.charactersFlow,
        _externalBackup,
        _worldUnlockCounts,
    ) { entities, chars, ext, unlockCounts ->
        refreshWorldUnlockCounts(entities)
        val extSlotIds = ext.availableBackups.map { it.slotId }.toSet()
        val charsBySlot = chars.groupBy { it.slotId }
        entities.map { entity ->
            val mode = runCatching { WorldMode.valueOf(entity.worldModeName) }.getOrDefault(WorldMode.FORGIVING)
            val slotChars = charsBySlot[entity.slotId].orEmpty()
            val activeChar = slotChars.firstOrNull { it.isActiveInWorld } ?: slotChars.firstOrNull()
            WorldSlotSummary(
                slotId = entity.slotId,
                worldName = entity.worldName,
                worldMode = mode,
                blocksMined = entity.blocksMined,
                phaseIndex = entity.phaseIndex,
                discoveredBiomeCount = entity.discoveredBiomeCount,
                isActive = entity.isActive,
                createdAtMs = entity.createdAt,
                lastSavedAtMs = entity.lastSavedAt,
                hasExternalBackup = entity.slotId in extSlotIds,
                worldSeed = entity.worldSeed,
                isLegacyIncompatible = (mode == WorldMode.TIME_FREEZE_DEBUG && entity.cddaSaveVersion < CDDA_TIER5_SAVE_VERSION),
                characterCount = slotChars.size,
                activeCharacterName = activeChar?.characterName.orEmpty(),
                worldUnlockCount = if (mode == WorldMode.TIME_FREEZE_DEBUG) unlockCounts[entity.slotId] ?: 0 else 0,
            )
        }.sortedWith(
            compareByDescending<WorldSlotSummary> { it.isActive }
                .thenByDescending { it.lastSavedAtMs },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    @Volatile
    private var pendingForceExternalBackup = false
    @Volatile
    private var pendingFlushSignal: CompletableDeferred<Unit>? = null

    private suspend fun awaitOutgoingSaveFlush() {
        if (_screenMode.value == GameScreenMode.TITLE || !_hud.value.loaded) return
        val signal = CompletableDeferred<Unit>()
        pendingFlushSignal = signal
        commands.post(GameCommand.RequestSaveFlush)
        withTimeoutOrNull(1_200L) { signal.await() }
        if (pendingFlushSignal === signal) pendingFlushSignal = null
    }

    val simulation = GameSimulation(
        input = input,
        commands = commands,
        audio = audio,
        onHudUpdate = { snap -> _hud.value = snap },
        onRequestSave = { saveSnap ->
            val forceExternal = pendingForceExternalBackup
            pendingForceExternalBackup = false
            val flushSignal = pendingFlushSignal
            pendingFlushSignal = null
            persistenceScope.launch {
                try {
                    saveMutex.withLock {
                        repository.saveWorld(saveSnap, makeActive = true)
                        externalBackupManager.recordUsedWorldName(saveSnap.meta.worldName)
                        if (forceExternal || externalBackupManager.shouldAutoMirror()) {
                            externalBackupManager.writeBackup(saveSnap).fold(
                                onSuccess = { summary ->
                                    val prev = _externalBackup.value
                                    val merged = (listOf(summary) + prev.availableBackups.filterNot { it.slotId == summary.slotId })
                                        .sortedByDescending { it.savedAtMs }
                                    _externalBackup.value = externalBackupManager.currentState(
                                        remoteSummary = summary,
                                        availableBackups = merged,
                                        statusMessage = if (forceExternal) {
                                            "Backed up \"${summary.worldName}\" (${summary.blocksMined} breaks)"
                                        } else {
                                            prev.statusMessage
                                        },
                                    )
                                },
                                onFailure = { err ->
                                    if (forceExternal) {
                                        val prev = _externalBackup.value
                                        _externalBackup.value = externalBackupManager.currentState(
                                            remoteSummary = prev.remoteBackupSummary,
                                            availableBackups = prev.availableBackups,
                                            statusMessage = err.message ?: "External backup failed",
                                        )
                                    }
                                },
                            )
                        }
                    }
                } finally {
                    flushSignal?.complete(Unit)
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
        onLoadStreamedColumn = { slotId, cx, cz, chunksY ->
            kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                repository.loadStreamedColumn(slotId, cx, cz, chunksY)
            }
        },
        onSaveStreamedColumns = { slotId, columns ->
            persistenceScope.launch {
                saveMutex.withLock {
                    repository.saveStreamedColumns(slotId, columns)
                }
            }
        },
    )

    val renderer = VoxelRenderer(simulation)

    init {
        syncTouchSettingsToEngine(_touchSettings.value, emitCommand = false)
        viewModelScope.launch(Dispatchers.Default) {
            renderer.prewarmCelestialArt()
            renderer.prewarmAtlas()
        }
        viewModelScope.launch {
            val loaded = repository.loadWorld()
            val payload = if (repository.isLegacyIncompatiblePayload(loaded)) {
                _legacySaveNotice.value =
                    "Pre-Tier-3A Cataclysm world \"${loaded.meta.worldName}\" requires a new character build. Create a new CDDA world or delete the legacy slot in Worlds."
                WorldLoadPayload(
                    meta = WorldMetaData(),
                    chunks = emptyList(),
                    slots = emptyList(),
                    bossProgress = List(5) { BossProgressRecord(it) },
                    isNewWorld = true,
                )
            } else {
                if (!loaded.isNewWorld) {
                    externalBackupManager.recordUsedWorldName(loaded.meta.worldName)
                }
                loaded
            }
            commands.post(GameCommand.LoadWorld(payload))
            syncTouchSettingsToEngine(_touchSettings.value, emitCommand = true)
            _screenMode.value = GameScreenMode.TITLE
            viewModelScope.launch(Dispatchers.IO) {
                _externalBackup.value = externalBackupManager.refreshState(activeSlotId = payload.meta.slotId)
            }
        }
    }

    private fun collectAllUsedNames(): Set<String> {
        val names = LinkedHashSet<String>()
        names.addAll(externalBackupManager.getUsedWorldNames())
        worldSlots.value.forEach { names.add(it.worldName) }
        _externalBackup.value.availableBackups.forEach { names.add(it.worldName) }
        if (_hud.value.hasExistingSave) {
            names.add(_hud.value.worldName)
        }
        return names
    }

    private fun generateUniqueSlotId(): String {
        val usedIds = HashSet<String>().apply {
            add(_hud.value.slotId)
            worldSlots.value.forEach { add(it.slotId) }
            _externalBackup.value.availableBackups.forEach { add(it.slotId) }
        }
        while (true) {
            val hex = Integer.toHexString(slotIdRng.nextInt()).padStart(8, '0')
            val candidate = "w_$hex"
            if (candidate !in usedIds) return candidate
        }
    }

    private fun generateUniqueCharacterId(): String {
        val usedIds = HashSet<String>().apply {
            cddaCharactersBySlot.value.values.flatten().forEach { add(it.characterId) }
        }
        while (true) {
            val hex = Integer.toHexString(slotIdRng.nextInt()).padStart(8, '0')
            val candidate = "c_$hex"
            if (candidate !in usedIds) return candidate
        }
    }

    fun openCddaCharacterCreator(target: CddaCharacterCreatorTarget) {
        _pendingCharacterCreator.value = target
        if (target is CddaCharacterCreatorTarget.ExistingWorld) {
            viewModelScope.launch {
                val realDay = repository.getDayNumberForSlot(target.slotId)
                val ledger = repository.getWorldUnlocksForSlot(target.slotId)
                val cur = _pendingCharacterCreator.value
                if (cur is CddaCharacterCreatorTarget.ExistingWorld && cur.slotId == target.slotId) {
                    _pendingCharacterCreator.value = cur.copy(
                        dayNumber = realDay,
                        worldUnlockLedger = ledger,
                    )
                }
            }
        }
    }

    fun cancelCddaCharacterCreator() {
        _pendingCharacterCreator.value = null
    }

    fun dismissLegacySaveNotice() {
        _legacySaveNotice.value = null
    }

    fun launchCddaCharacter(target: CddaCharacterCreatorTarget, rawBuild: CddaCharacterBuild) {
        val stampedBuild = rawBuild.copy(
            characterId = generateUniqueCharacterId(),
            saveVersion = CDDA_TIER5_SAVE_VERSION,
        )
        _pendingCharacterCreator.value = null
        _legacySaveNotice.value = null
        when (target) {
            is CddaCharacterCreatorTarget.NewWorld -> {
                startNewWorld(
                    mode = WorldMode.TIME_FREEZE_DEBUG,
                    customName = target.customWorldName,
                    customSeedInput = target.customSeedInput,
                    characterBuild = stampedBuild,
                )
            }
            is CddaCharacterCreatorTarget.ExistingWorld -> {
                persistenceScope.launch {
                    awaitOutgoingSaveFlush()
                    val payload = saveMutex.withLock {
                        repository.addNewCharacterToExistingWorld(target.slotId, stampedBuild)
                    } ?: return@launch
                    commands.post(GameCommand.LoadWorld(payload))
                    _activeDrawer.value = null
                    _screenMode.value = GameScreenMode.PLAYING
                    input.inPauseMenu = false
                    commands.post(GameCommand.StartPlaying)
                    _externalBackup.value = externalBackupManager.refreshState(activeSlotId = target.slotId)
                }
            }
        }
    }

    fun switchToCddaCharacter(slotId: String, characterId: String, playImmediately: Boolean = true) {
        persistenceScope.launch {
            awaitOutgoingSaveFlush()
            val payload = saveMutex.withLock {
                repository.switchToCddaCharacter(slotId, characterId)
            } ?: return@launch
            commands.post(GameCommand.LoadWorld(payload))
            if (playImmediately) {
                _activeDrawer.value = null
                _screenMode.value = GameScreenMode.PLAYING
                input.inPauseMenu = false
                commands.post(GameCommand.StartPlaying)
            }
            _externalBackup.value = externalBackupManager.refreshState(activeSlotId = slotId)
        }
    }

    fun deleteCddaCharacter(slotId: String, characterId: String) {
        persistenceScope.launch {
            val result = saveMutex.withLock {
                repository.deleteCddaCharacter(slotId, characterId)
            }
            if (result.fallbackPayload != null) {
                commands.post(GameCommand.LoadWorld(result.fallbackPayload))
            } else if (result.deletedActiveCharacter) {
                _activeDrawer.value = null
                _screenMode.value = GameScreenMode.TITLE
                input.inPauseMenu = false
                commands.post(GameCommand.ReturnToTitle)
            }
        }
    }

    fun previewRandomWorldName(): String =
        WorldNameGenerator.generateUnique(collectAllUsedNames())

    fun previewRandomSeed(): String =
        WorldSeedCodec.randomSeed().toString()

    fun onBackupFolderSelected(uri: Uri) {
        _externalBackup.value = _externalBackup.value.copy(isBusy = true, statusMessage = null)
        persistenceScope.launch {
            val (state, restoredList, primaryPayload) = saveMutex.withLock {
                val activeId = _hud.value.slotId
                val linked = externalBackupManager.linkFolder(uri, activeSlotId = activeId)
                val hudSnap = _hud.value
                val remoteHasProgress = linked.availableBackups.any { it.blocksMined > 0 || it.discoveredBiomeCount > 0 }
                val shouldAutoRestore = linked.hasBackupFile && (
                    !hudSnap.hasExistingSave ||
                        (hudSnap.blocksMined == 0 && hudSnap.discoveredBiomeCount == 0 && remoteHasProgress)
                    )
                if (shouldAutoRestore) {
                    val allDecoded = externalBackupManager.readAllBackups().getOrNull().orEmpty()
                    var activatedPayload: com.example.game.core.WorldLoadPayload? = null
                    allDecoded.forEachIndexed { idx, decoded ->
                        val importedPayload = repository.importBackupAsSlot(decoded, activate = (idx == 0))
                        externalBackupManager.recordUsedWorldName(importedPayload.meta.worldName)
                        if (idx == 0) activatedPayload = importedPayload
                    }
                    Triple(linked, allDecoded, activatedPayload)
                } else {
                    Triple(linked, emptyList(), null)
                }
            }
            if (primaryPayload != null && restoredList.isNotEmpty()) {
                val newest = restoredList.first()
                commands.post(GameCommand.LoadWorld(primaryPayload))
                val msg = if (restoredList.size == 1) {
                    "Restored P${newest.summary.phaseIndex + 1} ${newest.summary.phaseName} (${newest.summary.blocksMined} breaks) from \"${state.folderLabel}\""
                } else {
                    "Restored ${restoredList.size} worlds (active: \"${newest.summary.worldName}\", ${newest.summary.blocksMined} breaks) from \"${state.folderLabel}\""
                }
                _externalBackup.value = externalBackupManager.currentState(
                    remoteSummary = newest.summary,
                    availableBackups = restoredList.map { it.summary },
                    statusMessage = msg,
                )
            } else {
                _externalBackup.value = state
                val hudSnap = _hud.value
                val localHasProgress = hudSnap.hasExistingSave &&
                    (hudSnap.blocksMined > 0 || hudSnap.discoveredBiomeCount > 0 || hudSnap.placedBiomeCounts.isNotEmpty())
                val activeAlreadyBackedUp = state.availableBackups.any { it.slotId == hudSnap.slotId }
                if (!activeAlreadyBackedUp && localHasProgress && state.autoMirror) {
                    backupNowToExternalFolder()
                }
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
                externalBackupManager.setAutoMirror(enabled, activeSlotId = _hud.value.slotId)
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

    fun restoreFromExternalFolder(targetSlotId: String? = null) {
        if (!_externalBackup.value.isLinked) return
        _externalBackup.value = _externalBackup.value.copy(isBusy = true, statusMessage = null)
        persistenceScope.launch {
            val result = saveMutex.withLock {
                externalBackupManager.readBackup(targetSlotId).mapCatching { decoded ->
                    if (CddaLockSystem.isLegacyCddaSave(decoded.snapshot.meta.worldMode, decoded.snapshot.meta.skillsBlob)) {
                        val msg = "Pre-Tier-3A Cataclysm backup \"${decoded.summary.worldName}\" requires a new character build and cannot be restored."
                        _legacySaveNotice.value = msg
                        throw IllegalStateException(msg)
                    }
                    val payload = repository.importBackupAsSlot(decoded, activate = true)
                    externalBackupManager.recordUsedWorldName(payload.meta.worldName)
                    decoded to payload
                }
            }
            result.fold(
                onSuccess = { (decoded, payload) ->
                    commands.post(GameCommand.LoadWorld(payload))
                    _externalBackup.value = externalBackupManager.refreshState(
                        activeSlotId = payload.meta.slotId,
                        statusMessage = "Restored \"${decoded.summary.worldName}\" (${decoded.summary.blocksMined} breaks)",
                    )
                },
                onFailure = { err ->
                    val prev = _externalBackup.value
                    _externalBackup.value = externalBackupManager.currentState(
                        remoteSummary = prev.remoteBackupSummary,
                        availableBackups = prev.availableBackups,
                        statusMessage = err.message ?: "Restore failed",
                    )
                },
            )
        }
    }

    fun switchToWorldSlot(slotId: String, playImmediately: Boolean = false) {
        persistenceScope.launch {
            awaitOutgoingSaveFlush()
            val payload = saveMutex.withLock {
                repository.switchToSlot(slotId)
            } ?: return@launch
            commands.post(GameCommand.LoadWorld(payload))
            if (playImmediately) {
                _activeDrawer.value = null
                _screenMode.value = GameScreenMode.PLAYING
                commands.post(GameCommand.StartPlaying)
            }
            _externalBackup.value = externalBackupManager.refreshState(activeSlotId = slotId)
        }
    }

    fun renameWorldSlot(slotId: String, rawName: String) {
        val cleaned = WorldNameGenerator.sanitizeUserInput(rawName)
        if (cleaned.isEmpty()) return
        persistenceScope.launch {
            val updatedActivePayload = saveMutex.withLock {
                val ok = repository.renameSlot(slotId, cleaned)
                if (!ok) return@withLock null
                externalBackupManager.recordUsedWorldName(cleaned)
                if (_hud.value.slotId == slotId) {
                    repository.switchToSlot(slotId)
                } else {
                    null
                }
            }
            if (updatedActivePayload != null) {
                commands.post(GameCommand.LoadWorld(updatedActivePayload))
                if (externalBackupManager.shouldAutoMirror()) {
                    pendingForceExternalBackup = false
                    commands.post(GameCommand.RequestSaveFlush)
                }
            }
        }
    }

    fun deleteWorldSlot(slotId: String) {
        persistenceScope.launch {
            val fallbackPayload = saveMutex.withLock {
                repository.deleteSlot(slotId)
            }
            if (fallbackPayload != null) {
                commands.post(GameCommand.LoadWorld(fallbackPayload))
                _externalBackup.value = externalBackupManager.refreshState(activeSlotId = fallbackPayload.meta.slotId)
            }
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
            input.inPauseMenu = true
            input.simPaused = true
            input.clearActions()
        } else {
            val isPausedScreen = _screenMode.value != GameScreenMode.PLAYING
            input.inPauseMenu = isPausedScreen
            val pauseSim = (_activeDrawer.value != null || isPausedScreen)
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
                    viewDistanceChunks = cur.viewDistanceChunks,
                )
            )
        }
    }

    fun startPlaying() {
        _activeDrawer.value = null
        _screenMode.value = GameScreenMode.PLAYING
        input.inPauseMenu = false
        commands.post(GameCommand.StartPlaying)
    }

    fun startNewWorld(
        mode: WorldMode = WorldMode.CLASSIC,
        customName: String? = null,
        customSeedInput: String? = null,
        characterBuild: CddaCharacterBuild? = null,
    ) {
        val newSlotId = generateUniqueSlotId()
        val resolvedName = WorldNameGenerator.resolveName(customName, collectAllUsedNames())
        externalBackupManager.recordUsedWorldName(resolvedName)
        _activeDrawer.value = null

        if (mode != WorldMode.TRADITIONAL) {
            val resolvedSeed = if (mode == WorldMode.TIME_FREEZE_DEBUG) {
                WorldSeedCodec.resolveSeed(customSeedInput)
            } else {
                0L
            }
            val resolvedBuild = if (mode == WorldMode.TIME_FREEZE_DEBUG) {
                (characterBuild ?: CddaCharacterBuild.defaultSurvivor(characterId = generateUniqueCharacterId()))
                    .copy(saveVersion = CDDA_TIER5_SAVE_VERSION)
            } else null
            commands.post(
                GameCommand.NewWorld(
                    mode = mode,
                    slotId = newSlotId,
                    worldName = resolvedName,
                    worldSeed = resolvedSeed,
                    characterBuild = resolvedBuild,
                ),
            )
            _screenMode.value = GameScreenMode.PLAYING
            commands.post(GameCommand.StartPlaying)
            return
        }

        val resolvedSeed = WorldSeedCodec.resolveSeed(customSeedInput)
        _worldGenStatus.value = "Preparing world…"
        _screenMode.value = GameScreenMode.LOADING
        input.inPauseMenu = true
        input.simPaused = true
        input.clearActions()

        viewModelScope.launch(Dispatchers.Default) {
            val tempWorld = WorldGrid()
            val gen = TraditionalWorldGenerator.generate(tempWorld, resolvedSeed) { status ->
                _worldGenStatus.value = status
            }
            val chunkList = ArrayList<Pair<Int, ByteArray>>(tempWorld.totalChunks)
            for (i in 0 until tempWorld.totalChunks) {
                val c = tempWorld.chunks[i]
                if (c.any { it != BlockId.AIR }) {
                    chunkList.add(i to c)
                }
            }
            val chestSlots = ArrayList<ChestSlotSave>()
            for (chest in gen.chestLoot) {
                val packed = GrowthNode.packCoord(chest.x, chest.y, chest.z)
                chest.slots.take(RedstoneAndUtilitySystem.CHEST_SLOTS).forEachIndexed { idx, slot ->
                    if (!slot.isEmpty) {
                        chestSlots.add(ChestSlotSave(packed, idx, slot.itemId, slot.count, slot.durability, slot.enchant))
                    }
                }
            }
            val animalSaves = gen.animalSpawns.mapIndexed { idx, sp ->
                PassiveAnimalSave(
                    id = idx + 1,
                    kindName = sp.kind.name,
                    x = sp.x,
                    y = sp.y,
                    z = sp.z,
                    yaw = 0f,
                    fedTimer = 0f,
                    produceTimer = 45f,
                )
            }
            val starterSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            InventoryOps.addItem(starterSlots, ItemId.WOOD_PICKAXE, 1)
            InventoryOps.addItem(starterSlots, ItemId.WOOD_AXE, 1)
            InventoryOps.addItem(starterSlots, ItemId.WOOD_SWORD, 1)
            InventoryOps.addItem(starterSlots, BlockId.TORCH.toInt() and 0xFF, 16)
            InventoryOps.addItem(starterSlots, ItemId.BREAD, 6)
            InventoryOps.addItem(starterSlots, BlockId.OAK_PLANKS.toInt() and 0xFF, 16)
            val slotPairs = starterSlots.mapIndexedNotNull { idx, s -> if (!s.isEmpty) idx to s else null }

            val curHud = _hud.value
            val meta = WorldMetaData(
                slotId = newSlotId,
                worldName = resolvedName,
                worldMode = WorldMode.TRADITIONAL,
                worldSeed = gen.worldSeed,
                chunksX = tempWorld.chunksX,
                chunksY = tempWorld.chunksY,
                chunksZ = tempWorld.chunksZ,
                seaLevel = tempWorld.seaLevel,
                altarX = gen.altarX,
                altarY = gen.altarY,
                altarZ = gen.altarZ,
                portalX = gen.portalX,
                portalY = gen.portalY,
                portalZ = gen.portalZ,
                spawnX = gen.spawnX,
                spawnY = gen.spawnY,
                spawnZ = gen.spawnZ,
                playerX = gen.spawnX,
                playerY = gen.spawnY,
                playerZ = gen.spawnZ,
                yaw = 0f,
                pitch = -8f,
                autoJump = curHud.autoJump,
                lookSensitivity = curHud.lookSensitivity,
                fov = curHud.fov,
                viewDistanceChunks = curHud.viewDistanceChunks,
                soundEnabled = curHud.soundEnabled,
                showFps = curHud.showFps,
            )
            val payload = WorldLoadPayload(
                meta = meta,
                chunks = chunkList,
                slots = slotPairs,
                bossProgress = emptyList(),
                animals = animalSaves,
                chestSlots = chestSlots,
                isNewWorld = false,
            )
            commands.post(GameCommand.LoadWorld(payload))
            commands.post(GameCommand.StartPlaying)
            commands.post(GameCommand.RequestSaveFlush)
            _worldGenStatus.value = null
            _screenMode.value = GameScreenMode.PLAYING
        }
    }

    fun openDrawer(drawer: HudDrawer?) {
        val prev = _activeDrawer.value
        if (drawer == null && (prev == HudDrawer.CHEST || prev == HudDrawer.SIGN)) {
            commands.post(GameCommand.CloseInteractiveModal)
        }
        _activeDrawer.value = drawer
        input.inFurnaceDrawer = (drawer == HudDrawer.FURNACE)
        val isPausedScreen = (_screenMode.value != GameScreenMode.PLAYING || _customizingControls.value)
        input.inPauseMenu = isPausedScreen
        val pauseSim = (drawer != null || isPausedScreen)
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
                    input.inPauseMenu = true
                    input.simPaused = true
                    input.clearActions()
                    if (flushSave) {
                        commands.post(GameCommand.RequestSaveFlush)
                    }
                }
            }
            GameScreenMode.PAUSED -> {
                _screenMode.value = GameScreenMode.PLAYING
                input.inPauseMenu = false
                input.simPaused = false
            }
            else -> Unit
        }
    }

    fun returnToTitle() {
        _activeDrawer.value = null
        _screenMode.value = GameScreenMode.TITLE
        input.inPauseMenu = false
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
