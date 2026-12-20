package com.example

import android.os.Bundle
import android.opengl.GLSurfaceView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameViewModel
import com.example.game.HudDrawer
import com.example.game.core.GameScreenMode
import com.example.game.ui.DrawerHost
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.PauseOverlay
import com.example.game.ui.TitleOverlay
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.VoidCraftTheme
import com.example.ui.theme.VoidEmerald

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()
    private var glSurfaceView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            VoidCraftTheme {
                val hud by gameViewModel.hud.collectAsStateWithLifecycle()
                val screenMode by gameViewModel.screenMode.collectAsStateWithLifecycle()
                val activeDrawer by gameViewModel.activeDrawer.collectAsStateWithLifecycle()
                val context = LocalContext.current

                val glView = remember {
                    GLSurfaceView(context).apply {
                        setEGLContextClientVersion(3)
                        preserveEGLContextOnPause = true
                        setRenderer(gameViewModel.renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    }.also { glSurfaceView = it }
                }

                DisposableEffect(Unit) {
                    onDispose {
                        glSurfaceView = null
                    }
                }

                Box(modifier = Modifier.fillMaxSize().background(ObsidianSlateDeep)) {
                    // Full-bleed hardware-accelerated 3D OpenGL ES 3.0 world
                    AndroidView(
                        factory = { glView },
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
                                    text = "VOIDCRAFT ONE",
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
                                onNewWorld = { gameViewModel.startNewWorld() },
                                onOpenSettings = { gameViewModel.openDrawer(HudDrawer.SETTINGS) },
                            )
                        }
                        GameScreenMode.PLAYING -> {
                            if (activeDrawer == null) {
                                GameHudOverlay(
                                    hud = hud,
                                    input = gameViewModel.input,
                                    onCommand = { gameViewModel.commands.post(it) },
                                    onToggleDrawer = { gameViewModel.toggleDrawer(it) },
                                    onTogglePause = { gameViewModel.togglePause() },
                                )
                            }
                        }
                        GameScreenMode.PAUSED -> {
                            if (activeDrawer == null) {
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
                            onCommand = { gameViewModel.commands.post(it) },
                            onClose = { gameViewModel.openDrawer(null) },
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
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView?.onResume()
    }

    override fun onPause() {
        gameViewModel.flushSave()
        glSurfaceView?.onPause()
        super.onPause()
    }
}
