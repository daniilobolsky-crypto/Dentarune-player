package com.dentarune.player

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.dentarune.player.data.repository.AudioRepository
import com.dentarune.player.navigation.IntentRouter
import com.dentarune.player.ui.i18n.LocalAppStrings
import com.dentarune.player.ui.i18n.SystemLocaleBridge
import com.dentarune.player.ui.i18n.stringsForLanguage
import com.dentarune.player.ui.layout.LocalLayoutProfile
import com.dentarune.player.ui.layout.calculateLayoutProfile
import com.dentarune.player.ui.screens.MainMusicScreen
import com.dentarune.player.ui.theme.DentarunePlayerTheme
import com.dentarune.player.ui.viewmodel.MusicPlayerViewModel
import java.io.File

const val MAX_APP_FONT_SCALE = 1.0f
const val RESPECT_SYSTEM_MAX_FONT_SCALE = 1.3f

private val coilInitLock = Any()
@Volatile
private var isCoilImageLoaderInitialized = false

@UnstableApi
class MainActivity : AppCompatActivity() {
    private val viewModel: MusicPlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val savedThemeMode = AudioRepository.getSavedAppThemeModeSync(this)
        val initialWindowBg = if (savedThemeMode.isLight) AndroidColor.WHITE else AndroidColor.BLACK
        window.setBackgroundDrawable(ColorDrawable(initialWindowBg))
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(initialWindowBg))
        window.statusBarColor = initialWindowBg
        window.navigationBarColor = initialWindowBg
        enableEdgeToEdge()
        configureDisplayCutoutAndStatusBar()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = savedThemeMode.isLight
            isAppearanceLightNavigationBars = savedThemeMode.isLight
        }
        viewModel.syncWithSystemPerAppLocaleIfPresent()
        handleIncomingIntent(intent)
        ensureCoilImageLoaderInitialized()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val strings = stringsForLanguage(uiState.appLanguage)

            LaunchedEffect(uiState.appThemeMode) {
                val bg = if (uiState.appThemeMode.isLight) AndroidColor.WHITE else AndroidColor.BLACK
                window.setBackgroundDrawable(ColorDrawable(bg))
                window.statusBarColor = bg
                window.navigationBarColor = bg
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = uiState.appThemeMode.isLight
                    isAppearanceLightNavigationBars = uiState.appThemeMode.isLight
                }
            }

            val base = LocalDensity.current
            val maxScale = if (uiState.respectSystemFontScale) {
                RESPECT_SYSTEM_MAX_FONT_SCALE
            } else {
                MAX_APP_FONT_SCALE
            }
            val appliedFontScale = base.fontScale.coerceAtMost(maxScale)

            LaunchedEffect(base.fontScale, appliedFontScale, uiState.respectSystemFontScale) {
                Log.i(
                    "FontScaleGuard",
                    "System fontScale=${base.fontScale}, applied fontScale=$appliedFontScale " +
                        "(maxScale=$maxScale, respectSystem=${uiState.respectSystemFontScale}, density=${base.density})"
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val layoutProfile = remember(maxWidth, maxHeight) {
                    calculateLayoutProfile(maxWidth, maxHeight)
                }
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = base.density,
                        fontScale = appliedFontScale
                    ),
                    LocalAppStrings provides strings,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                    LocalLayoutProfile provides layoutProfile
                ) {
                    DentarunePlayerTheme(themeMode = uiState.appThemeMode) {
                        MainMusicScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(incomingIntent: Intent?) {
        val navEvent = IntentRouter.parseAndConsumeIntent(incomingIntent) ?: return
        viewModel.onExternalNavigationEvent(navEvent)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegroundChanged(true)
    }

    override fun onStop() {
        viewModel.onAppForegroundChanged(false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        configureDisplayCutoutAndStatusBar()
        viewModel.syncWithSystemPerAppLocaleIfPresent()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureDisplayCutoutAndStatusBar()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        configureDisplayCutoutAndStatusBar()
        val sysPerApp = SystemLocaleBridge.getSystemPerAppLanguage(this)
        if (sysPerApp != null) {
            viewModel.onSystemLocaleChangedExternally(sysPerApp)
        }
    }

    private fun configureDisplayCutoutAndStatusBar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            if (lp.layoutInDisplayCutoutMode != WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES) {
                lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = lp
            }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }

    private fun ensureCoilImageLoaderInitialized() {
        if (isCoilImageLoaderInitialized) return
        synchronized(coilInitLock) {
            if (isCoilImageLoaderInitialized) return
            val appCtx = applicationContext
            Coil.setImageLoader(
                ImageLoader.Builder(appCtx)
                    .memoryCache {
                        MemoryCache.Builder(appCtx)
                            .maxSizePercent(0.30)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(File(appCtx.cacheDir, "coil_artwork_disk_cache"))
                            .maxSizeBytes(256L * 1024L * 1024L)
                            .build()
                    }
                    .allowHardware(true)
                    .crossfade(false)
                    .build()
            )
            isCoilImageLoaderInitialized = true
        }
    }
}
