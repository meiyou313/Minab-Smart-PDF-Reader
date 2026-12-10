package com.minab.smartpdf

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.minab.smartpdf.core.AppLocaleManager
import com.minab.smartpdf.data.local.SettingsDataStore
import com.minab.smartpdf.domain.model.AppSettings
import com.minab.smartpdf.ui.MinabNavGraph
import com.minab.smartpdf.ui.Routes
import com.minab.smartpdf.ui.theme.MinabTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    private val volumeKeyEvents = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    private var incomingPdfUri by mutableStateOf<String?>(null)
    private var volumePagingEnabled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialSettings = runBlocking { settingsDataStore.settingsFlow.first() }
        AppLocaleManager.applyLanguage(initialSettings.appLanguage)
        incomingPdfUri = extractPdfUri(intent)

        setContent {
            val settings by settingsDataStore.settingsFlow.collectAsStateWithLifecycle(initialValue = initialSettings)
            val navController = rememberNavController()

            LaunchedEffect(settings.lockOrientation, settings.volumeKeysPaging) {
                volumePagingEnabled = settings.volumeKeysPaging
                requestedOrientation = if (settings.lockOrientation) {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            MinabTheme(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor,
                accentPalette = settings.accentPalette,
                fontScale = settings.fontScale,
                appLanguage = settings.appLanguage
            ) {
                MinabNavGraph(
                    navController = navController,
                    startDestination = if (initialSettings.hasCompletedOnboarding) Routes.LIBRARY else Routes.ONBOARDING,
                    externalPdfUri = incomingPdfUri,
                    onExternalPdfHandled = { incomingPdfUri = null },
                    onCompleteOnboarding = {
                        lifecycleScope.launch {
                            settingsDataStore.update { it.copy(hasCompletedOnboarding = true) }
                        }
                    },
                    volumeKeyEvents = volumeKeyEvents
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        incomingPdfUri = extractPdfUri(intent)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (volumePagingEnabled) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                volumeKeyEvents.tryEmit(1)
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                volumeKeyEvents.tryEmit(-1)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun extractPdfUri(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_VIEW) {
            return intent.data?.toString()
        }
        return null
    }
}
