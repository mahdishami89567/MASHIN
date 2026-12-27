package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppScreen
import com.example.data.GarageSheet
import com.example.ui.DrivingHudOverlay
import com.example.ui.GarageMenuOverlay
import com.example.ui.SplashScreen
import com.example.ui.theme.DandehAkharTheme

class MainActivity : ComponentActivity() {
    val shop by lazy { MyketShop(this,vm) }
    override fun onDestroy(){
        shop.close()
        super.onDestroy()
    }
    private val vm: GameEngineViewModel by viewModels()
    private var updateChecked = false
    private var glSurfaceView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateChecked = savedInstanceState?.getBoolean("myketChecked") == true
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            DandehAkharTheme {
                val screen by vm.screen.collectAsStateWithLifecycle()
                val loadProgress by vm.loadProgress.collectAsStateWithLifecycle()
                val loadStatus by vm.loadStatus.collectAsStateWithLifecycle()
                val profile by vm.profile.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val activeMode by vm.activeMode.collectAsStateWithLifecycle()
                val previewCarId by vm.previewCarId.collectAsStateWithLifecycle()
                val customization by vm.customization.collectAsStateWithLifecycle()
                val tuning by vm.tuning.collectAsStateWithLifecycle()
                val garageSheet by vm.garageSheet.collectAsStateWithLifecycle()
                val telemetry by vm.telemetry.collectAsStateWithLifecycle()
                val isPaused by vm.isPaused.collectAsStateWithLifecycle()
                val photoMode by vm.photoMode.collectAsStateWithLifecycle()
                val modeResult by vm.modeResult.collectAsStateWithLifecycle()
                val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()

                LaunchedEffect(toastMsg) {
                    toastMsg?.let {
                        Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                        vm.clearToast()
                    }
                }

                // Proper BackHandler navigation across Garage sheets & Driving pause state
                BackHandler(enabled = screen != AppScreen.SPLASH) {
                    when (screen) {
                        AppScreen.GARAGE -> {
                            if (garageSheet != GarageSheet.NONE) vm.openSheet(when(garageSheet){
                                    GarageSheet.CUSTOMIZE->GarageSheet.PARTS
                                    GarageSheet.TUNING->GarageSheet.UPGRADES
                                    GarageSheet.ONLINE_INFO->GarageSheet.START
                                    else->GarageSheet.NONE
                                })
                            else finish()
                        }
                        AppScreen.DRIVING -> {
                            if (photoMode) vm.togglePhotoMode()
                            else vm.togglePause()
                        }
                        AppScreen.SPLASH -> {}
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Persistent native OpenGL ES 2.0 3D engine view running underneath Compose UI
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(vm.renderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glSurfaceView = this
                            }
                        },
                    )

                    when (screen) {
                        AppScreen.SPLASH -> SplashScreen(progress = loadProgress, statusText = loadStatus)
                        AppScreen.GARAGE -> GarageMenuOverlay(
                            shop=shop,
                            vm = vm,
                            profile = profile,
                            settings = settings,
                            activeMode = activeMode,
                            previewCarId = previewCarId,
                            customization = customization,
                            tuning = tuning,
                            activeSheet = garageSheet,
                        )
                        AppScreen.DRIVING -> DrivingHudOverlay(
                            vm = vm,
                            telemetry = telemetry,
                            settings = settings,
                            activeMode = activeMode,
                            isPaused = isPaused,
                            photoMode = photoMode,
                            modeResult = modeResult,
                            minimapBuildings = vm.renderer.getMinimapBuildings(),
                        )
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("myketChecked", updateChecked)
        super.onSaveInstanceState(outState)
    }

    override fun onPostResume() {
        super.onPostResume()
        if (!updateChecked && !isFinishing) {
            updateChecked = true
            MyketIntents.checkUpdate(this)
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glSurfaceView?.onResume()
        vm.onHostResume()
    }

    override fun onPause() {
        super.onPause()
        vm.renderer.room.radio.stop()
        glSurfaceView?.onPause()
        vm.onHostPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
