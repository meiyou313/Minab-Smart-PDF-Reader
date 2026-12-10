package com.minab.smartpdf

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.minab.smartpdf.core.AppLocaleManager
import com.minab.smartpdf.core.ReleaseInfo
import com.minab.smartpdf.core.UpdateCheckResult
import com.minab.smartpdf.core.UpdateChecker
import com.minab.smartpdf.data.local.SettingsDataStore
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

    @Inject
    lateinit var updateChecker: UpdateChecker

    private val volumeKeyEvents = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    private var incomingPdfUri by mutableStateOf<String?>(null)
    private var volumePagingEnabled = false
    private var startupUpdateRelease by mutableStateOf<ReleaseInfo?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialSettings = runBlocking { settingsDataStore.settingsFlow.first() }
        AppLocaleManager.applyLanguage(initialSettings.appLanguage)
        incomingPdfUri = extractPdfUri(intent)

        if (initialSettings.autoCheckUpdates) {
            lifecycleScope.launch {
                val res = updateChecker.checkForUpdate(BuildConfig.VERSION_NAME, initialSettings.proxyConfig)
                if (res is UpdateCheckResult.UpdateAvailable) {
                    startupUpdateRelease = res.release
                }
            }
        }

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

                startupUpdateRelease?.let { release ->
                    AlertDialog(
                        onDismissRequest = { startupUpdateRelease = null },
                        title = { Text("${stringResource(R.string.update_available_title)} (${release.tagName})") },
                        text = { Text(release.notes.ifBlank { release.title }) },
                        confirmButton = {
                            Button(onClick = {
                                val target = release.apkDownloadUrl ?: release.releasePageUrl
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                startupUpdateRelease = null
                            }) {
                                Text(stringResource(R.string.download_update))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { startupUpdateRelease = null }) {
                                Text(stringResource(R.string.close))
                            }
                        }
                    )
                }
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
