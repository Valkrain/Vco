package com.example

import android.os.Bundle
import android.opengl.GLSurfaceView
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameViewModel
import com.example.game.HudDrawer
import com.example.game.core.GameCommand
import com.example.game.core.GameScreenMode
import com.example.game.core.CddaCharacterCreatorTarget
import com.example.game.ui.CddaCharacterCreatorOverlay
import com.example.game.ui.DrawerHost
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.PauseOverlay
import com.example.game.ui.TitleOverlay
import com.example.game.ui.TouchCustomizeOverlay
import com.example.game.ui.WorldSlotsDialog
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.VoidCraftTheme
import com.example.ui.theme.VoidEmerald

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.post { hideSystemBars() }

        setContent {
            VoidCraftTheme {
                val hud by gameViewModel.hud.collectAsStateWithLifecycle()
                val screenMode by gameViewModel.screenMode.collectAsStateWithLifecycle()
                val activeDrawer by gameViewModel.activeDrawer.collectAsStateWithLifecycle()
                val touchSettings by gameViewModel.touchSettings.collectAsStateWithLifecycle()
                val customizingControls by gameViewModel.customizingControls.collectAsStateWithLifecycle()
                val externalBackup by gameViewModel.externalBackup.collectAsStateWithLifecycle()
                val worldSlots by gameViewModel.worldSlots.collectAsStateWithLifecycle()
                val worldGenStatus by gameViewModel.worldGenStatus.collectAsStateWithLifecycle()
                val pendingCharacterCreator by gameViewModel.pendingCharacterCreator.collectAsStateWithLifecycle()
                val legacySaveNotice by gameViewModel.legacySaveNotice.collectAsStateWithLifecycle()
                val cddaCharactersBySlot by gameViewModel.cddaCharactersBySlot.collectAsStateWithLifecycle()
                var showInGameWorldsRoster by remember { mutableStateOf(false) }
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current

                val backupFolderPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree(),
                ) { uri ->
                    if (uri != null) {
                        gameViewModel.onBackupFolderSelected(uri)
                    }
                }

                val glView = remember(context) {
                    GLSurfaceView(context).apply {
                        setEGLContextClientVersion(3)
                        preserveEGLContextOnPause = true
                        setRenderer(gameViewModel.renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    }
                }

                DisposableEffect(lifecycleOwner, glView) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> glView.onResume()
                            Lifecycle.Event.ON_PAUSE -> {
                                // Drain a clean GL-thread save snapshot before suspending the GL loop.
                                if (gameViewModel.simulation.loaded && gameViewModel.simulation.hasExistingSave) {
                                    val latch = CountDownLatch(1)
                                    glView.queueEvent {
                                        try {
                                            if (gameViewModel.simulation.loaded && gameViewModel.simulation.hasExistingSave) {
                                                gameViewModel.simulation.flushSaveNow()
                                            }
                                        } finally {
                                            latch.countDown()
                                        }
                                    }
                                    runCatching { latch.await(250, TimeUnit.MILLISECONDS) }
                                }
                                glView.onPause()
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        glView.onResume()
                    }
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                Box(modifier = Modifier.fillMaxSize().background(ObsidianSlateDeep)) {
                    // Full-bleed hardware-accelerated 3D OpenGL ES 3.0 world
                    AndroidView(
                        factory = { glView },
                        onRelease = { view -> view.onPause() },
                        modifier = Modifier.fillMaxSize(),
                    )

                    when (screenMode) {
                        GameScreenMode.LOADING -> {
                            Box(
                                modifier = Modifier.fillMaxSize().background(ObsidianSlateDeep),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = VoidEmerald)
                                Text(
                                    text = worldGenStatus ?: stringResource(R.string.loading_brand),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = VoidEmerald,
                                    modifier = Modifier.align(Alignment.BottomCenter),
                                )
                            }
                        }
                        GameScreenMode.TITLE -> {
                            TitleOverlay(
                                hud = hud,
                                onPlay = { gameViewModel.startPlaying() },
                                onNewWorld = { mode -> gameViewModel.startNewWorld(mode) },
                                onOpenSettings = { gameViewModel.openDrawer(HudDrawer.SETTINGS) },
                                externalBackup = externalBackup,
                                onPickBackupFolder = { backupFolderPicker.launch(null) },
                                onBackupNow = { gameViewModel.backupNowToExternalFolder() },
                                onRestoreFromBackup = { gameViewModel.restoreFromExternalFolder() },
                                onToggleBackupAutoSync = { gameViewModel.setExternalAutoMirror(it) },
                                onUnlinkBackupFolder = { gameViewModel.unlinkBackupFolder() },
                                onNewWorldNamed = { mode, name -> gameViewModel.startNewWorld(mode, name) },
                                onNewWorldWithSeed = { mode, name, seed -> gameViewModel.startNewWorld(mode, name, seed) },
                                worldSlots = worldSlots,
                                onSwitchSlot = { id, play -> gameViewModel.switchToWorldSlot(id, play) },
                                onRenameSlot = { id, name -> gameViewModel.renameWorldSlot(id, name) },
                                onDeleteSlot = { id -> gameViewModel.deleteWorldSlot(id) },
                                onRestoreExternalSlot = { summary -> gameViewModel.restoreFromExternalFolder(summary.slotId) },
                                onPreviewRandomName = { gameViewModel.previewRandomWorldName() },
                                onPreviewRandomSeed = { gameViewModel.previewRandomSeed() },
                                legacySaveNotice = legacySaveNotice,
                                onDismissLegacyNotice = { gameViewModel.dismissLegacySaveNotice() },
                                cddaCharactersBySlot = cddaCharactersBySlot,
                                onOpenCddaCreatorForNewWorld = { name, seed ->
                                    gameViewModel.openCddaCharacterCreator(
                                        CddaCharacterCreatorTarget.NewWorld(name, seed),
                                    )
                                },
                                onOpenCddaCreatorForExistingWorld = { slotId, worldName, dayNum ->
                                    gameViewModel.openCddaCharacterCreator(
                                        CddaCharacterCreatorTarget.ExistingWorld(slotId, worldName, dayNum),
                                    )
                                },
                                onSwitchCddaCharacter = { slotId, charId, play ->
                                    gameViewModel.switchToCddaCharacter(slotId, charId, play)
                                },
                                onDeleteCddaCharacter = { slotId, charId ->
                                    gameViewModel.deleteCddaCharacter(slotId, charId)
                                },
                            )
                        }
                        GameScreenMode.PLAYING -> {
                            if (activeDrawer == null && !customizingControls) {
                                BackHandler { gameViewModel.togglePause(flushSave = false) }
                                GameHudOverlay(
                                    hud = hud,
                                    input = gameViewModel.input,
                                    touchSettings = touchSettings,
                                    onCommand = { gameViewModel.commands.post(it) },
                                    onToggleDrawer = { gameViewModel.toggleDrawer(it) },
                                    onTogglePause = { gameViewModel.togglePause() },
                                    onCreateNewCharacterInWorld = {
                                        gameViewModel.openCddaCharacterCreator(
                                            CddaCharacterCreatorTarget.ExistingWorld(
                                                slotId = hud.slotId,
                                                worldName = hud.worldName,
                                                dayNumber = 1,
                                            ),
                                        )
                                    },
                                    onOpenWorldsAndCharacters = { showInGameWorldsRoster = true },
                                )
                            }
                        }
                        GameScreenMode.PAUSED -> {
                            if (activeDrawer == null && !customizingControls) {
                                PauseOverlay(
                                    onResume = { gameViewModel.togglePause() },
                                    onOpenSettings = { gameViewModel.openDrawer(HudDrawer.SETTINGS) },
                                    onSave = { gameViewModel.flushSave() },
                                    onTitle = { gameViewModel.returnToTitle() },
                                )
                            }
                        }
                    }

                    activeDrawer?.let { drawer ->
                        DrawerHost(
                            drawer = drawer,
                            hud = hud,
                            touchSettings = touchSettings,
                            onUpdateTouchSettings = { gameViewModel.updateTouchSettings(it) },
                            onOpenCustomizeControls = { gameViewModel.openCustomizeControls(true) },
                            onCommand = { gameViewModel.commands.post(it) },
                            onClose = { gameViewModel.openDrawer(null) },
                            externalBackup = externalBackup,
                            onPickBackupFolder = { backupFolderPicker.launch(null) },
                            onBackupNow = { gameViewModel.backupNowToExternalFolder() },
                            onRestoreFromBackup = { gameViewModel.restoreFromExternalFolder() },
                            onToggleBackupAutoSync = { gameViewModel.setExternalAutoMirror(it) },
                            onUnlinkBackupFolder = { gameViewModel.unlinkBackupFolder() },
                        )
                    }

                    if (customizingControls) {
                        TouchCustomizeOverlay(
                            settings = touchSettings,
                            onUpdate = { gameViewModel.updateTouchSettings(it) },
                            onDone = { gameViewModel.openCustomizeControls(false) },
                        )
                    }

                    if (showInGameWorldsRoster) {
                        WorldSlotsDialog(
                            worldSlots = worldSlots,
                            externalBackup = externalBackup,
                            onSwitchSlot = { id, play ->
                                showInGameWorldsRoster = false
                                gameViewModel.switchToWorldSlot(id, play)
                            },
                            onRenameSlot = { id, name -> gameViewModel.renameWorldSlot(id, name) },
                            onDeleteSlot = { id -> gameViewModel.deleteWorldSlot(id) },
                            onRestoreExternalSlot = { summary -> gameViewModel.restoreFromExternalFolder(summary.slotId) },
                            onCreateNewWorld = {
                                showInGameWorldsRoster = false
                                gameViewModel.returnToTitle()
                            },
                            onPreviewRandomName = { gameViewModel.previewRandomWorldName() },
                            onDismiss = { showInGameWorldsRoster = false },
                            cddaCharactersBySlot = cddaCharactersBySlot,
                            onSwitchCddaCharacter = { slotId, charId, play ->
                                showInGameWorldsRoster = false
                                gameViewModel.switchToCddaCharacter(slotId, charId, play)
                            },
                            onCreateCharacterInWorld = { slotId, worldName, dayNum ->
                                showInGameWorldsRoster = false
                                gameViewModel.openCddaCharacterCreator(
                                    CddaCharacterCreatorTarget.ExistingWorld(slotId, worldName, dayNum),
                                )
                            },
                            onDeleteCddaCharacter = { slotId, charId ->
                                gameViewModel.deleteCddaCharacter(slotId, charId)
                            },
                        )
                    }

                    pendingCharacterCreator?.let { target ->
                        CddaCharacterCreatorOverlay(
                            target = target,
                            onCancel = { gameViewModel.cancelCddaCharacterCreator() },
                            onLaunch = { build -> gameViewModel.launchCddaCharacter(target, build) },
                        )
                    }
                }
            }
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.post { hideSystemBars() }
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (isJoystick && event.action == MotionEvent.ACTION_MOVE) {
            val inp = gameViewModel.input
            inp.gamepadConnected = true
            fun dead(v: Float): Float = if (kotlin.math.abs(v) < 0.14f) 0f else v
            inp.moveX = dead(event.getAxisValue(MotionEvent.AXIS_X))
            inp.moveY = -dead(event.getAxisValue(MotionEvent.AXIS_Y))
            val rx = dead(event.getAxisValue(MotionEvent.AXIS_Z))
            val ry = dead(event.getAxisValue(MotionEvent.AXIS_RZ))
            inp.stickLookX = rx
            inp.stickLookY = ry
            inp.isMining = event.getAxisValue(MotionEvent.AXIS_RTRIGGER) > 0.45f
            val lTrig = event.getAxisValue(MotionEvent.AXIS_LTRIGGER) > 0.45f
            if (lTrig && !inp.isPlacing) inp.placeQueued = true
            inp.isPlacing = lTrig
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val inp = gameViewModel.input
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (isGamepad) inp.gamepadConnected = true
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> {
                inp.jumpHeld = true
                if (event.repeatCount == 0) inp.jumpQueued = true
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_SHIFT_LEFT -> {
                if (event.repeatCount == 0) gameViewModel.commands.post(GameCommand.ToggleSneak)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_F -> {
                if (event.repeatCount == 0) inp.attackQueued = true
                return true
            }
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_E -> {
                if (event.repeatCount == 0) gameViewModel.toggleDrawer(HudDrawer.CRAFT)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                val prev = (gameViewModel.hud.value.selectedHotbarIndex + 8) % 9
                gameViewModel.commands.post(GameCommand.SelectHotbar(prev))
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                val next = (gameViewModel.hud.value.selectedHotbarIndex + 1) % 9
                gameViewModel.commands.post(GameCommand.SelectHotbar(next))
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ESCAPE -> {
                if (event.repeatCount == 0) gameViewModel.togglePause()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_CTRL_LEFT -> {
                if (event.repeatCount == 0) gameViewModel.commands.post(GameCommand.ToggleSprint)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_F5 -> {
                if (event.repeatCount == 0) gameViewModel.commands.post(GameCommand.ToggleCamera)
                return true
            }
            KeyEvent.KEYCODE_W -> { inp.moveY = 1f; return true }
            KeyEvent.KEYCODE_S -> { inp.moveY = -1f; return true }
            KeyEvent.KEYCODE_A -> { inp.moveX = -1f; return true }
            KeyEvent.KEYCODE_D -> { inp.moveX = 1f; return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val inp = gameViewModel.input
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> { inp.jumpHeld = false; return true }
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_S -> { inp.moveY = 0f; return true }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_D -> { inp.moveX = 0f; return true }
        }
        return super.onKeyUp(keyCode, event)
    }
}
