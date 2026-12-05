package io.appfactory.fretpulse

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.appfactory.fretpulse.domain.model.ThemeMode
import io.appfactory.fretpulse.domain.model.UserSettings
import io.appfactory.fretpulse.platform.AppLocaleManager
import io.appfactory.fretpulse.ui.AppRoot
import io.appfactory.fretpulse.ui.BenchTab
import io.appfactory.fretpulse.ui.theme.FretPulseTheme

class MainActivity : ComponentActivity() {
    private var navDispatchNonce by mutableIntStateOf(0)
    private var requestedTab by mutableStateOf(BenchTab.TUNER)
    private var audioDispatchNonce by mutableIntStateOf(0)
    private var incomingAudioUri by mutableStateOf<Uri?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState != null) {
            navDispatchNonce = savedInstanceState.getInt(KEY_NAV_DISPATCH_NONCE, 0)
            requestedTab =
                savedInstanceState
                    .getString(KEY_REQUESTED_TAB)
                    ?.let { name -> BenchTab.entries.firstOrNull { it.name == name } }
                    ?: BenchTab.TUNER
            audioDispatchNonce = savedInstanceState.getInt(KEY_AUDIO_DISPATCH_NONCE, 0)
            incomingAudioUri =
                savedInstanceState
                    .getString(KEY_INCOMING_AUDIO_URI)
                    ?.takeIf { it.isNotBlank() }
                    ?.let(Uri::parse)
        } else {
            handleIncomingIntent(intent)
        }

        val container = (application as? FretPulseApplication)?.appContainer ?: AppContainer(applicationContext)

        setContent {
            val settings by container.preferencesRepository.settings.collectAsStateWithLifecycle(
                initialValue = UserSettings(),
            )
            val systemDark = isSystemInDarkTheme()
            val resolvedDark =
                when (settings.themeMode) {
                    ThemeMode.SYSTEM -> systemDark
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }

            LaunchedEffect(resolvedDark) {
                val style =
                    if (resolvedDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            FretPulseTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColorEnabled,
            ) {
                AppRoot(
                    tabNavEvent = if (navDispatchNonce > 0) navDispatchNonce to requestedTab else null,
                    sharedAudioUri = incomingAudioUri,
                    sharedAudioNonce = audioDispatchNonce,
                    onSharedUriHandled = { incomingAudioUri = null },
                    container = container,
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_NAV_DISPATCH_NONCE, navDispatchNonce)
        outState.putString(KEY_REQUESTED_TAB, requestedTab.name)
        outState.putInt(KEY_AUDIO_DISPATCH_NONCE, audioDispatchNonce)
        outState.putString(KEY_INCOMING_AUDIO_URI, incomingAudioUri?.toString())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_OPEN_TUNER -> triggerTabNavigation(BenchTab.TUNER)
            ACTION_OPEN_METRONOME -> triggerTabNavigation(BenchTab.METRONOME)
            ACTION_OPEN_LOOPER -> triggerTabNavigation(BenchTab.LOOPER)
            Intent.ACTION_SEND -> {
                val uri = extractStreamUri(intent)
                if (uri != null) {
                    triggerSharedAudioImport(uri)
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri != null) {
                    triggerSharedAudioImport(uri)
                }
            }
        }
    }

    private fun triggerSharedAudioImport(uri: Uri) {
        incomingAudioUri = uri
        audioDispatchNonce++
        triggerTabNavigation(BenchTab.LOOPER)
    }

    private fun triggerTabNavigation(tab: BenchTab) {
        requestedTab = tab
        navDispatchNonce++
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUri(intent: Intent): Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        intent.getParcelableExtra(Intent.EXTRA_STREAM)
    }

    companion object {
        const val ACTION_OPEN_TUNER = "io.appfactory.fretpulse.action.OPEN_TUNER"
        const val ACTION_OPEN_METRONOME = "io.appfactory.fretpulse.action.OPEN_METRONOME"
        const val ACTION_OPEN_LOOPER = "io.appfactory.fretpulse.action.OPEN_LOOPER"

        private const val KEY_NAV_DISPATCH_NONCE = "nav_dispatch_nonce"
        private const val KEY_REQUESTED_TAB = "requested_tab"
        private const val KEY_AUDIO_DISPATCH_NONCE = "audio_dispatch_nonce"
        private const val KEY_INCOMING_AUDIO_URI = "incoming_audio_uri"
    }
}
