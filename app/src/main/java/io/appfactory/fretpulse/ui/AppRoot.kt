package io.appfactory.fretpulse.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.appfactory.fretpulse.AppContainer
import io.appfactory.fretpulse.FretPulseApplication
import io.appfactory.fretpulse.ui.screens.LooperScreen
import io.appfactory.fretpulse.ui.screens.MetronomeScreen
import io.appfactory.fretpulse.ui.screens.SettingsScreen
import io.appfactory.fretpulse.ui.screens.TunerScreen
import io.appfactory.fretpulse.ui.viewmodels.LooperViewModel
import io.appfactory.fretpulse.ui.viewmodels.MetronomeViewModel
import io.appfactory.fretpulse.ui.viewmodels.SettingsViewModel
import io.appfactory.fretpulse.ui.viewmodels.TunerViewModel

@Composable
fun AppRoot(
    modifier: Modifier = Modifier,
    initialTab: BenchTab = BenchTab.TUNER,
    tabNavEvent: Pair<Int, BenchTab>? = null,
    sharedAudioUri: Uri? = null,
    sharedAudioNonce: Int = 0,
    onSharedUriHandled: () -> Unit = {},
    container: AppContainer? = null,
) {
    val context = LocalContext.current
    val resolvedContainer =
        remember(container, context) {
            container
                ?: (context.applicationContext as? FretPulseApplication)?.appContainer
                ?: AppContainer(context.applicationContext)
        }

    val tunerVm: TunerViewModel = viewModel(factory = TunerViewModel.factory(resolvedContainer))
    val metronomeVm: MetronomeViewModel = viewModel(factory = MetronomeViewModel.factory(resolvedContainer))
    val looperVm: LooperViewModel = viewModel(factory = LooperViewModel.factory(resolvedContainer))
    val settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(resolvedContainer))

    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    var lastHandledNonce by rememberSaveable { mutableIntStateOf(0) }
    var lastHandledAudioNonce by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(tabNavEvent) {
        if (tabNavEvent != null && tabNavEvent.first != lastHandledNonce) {
            lastHandledNonce = tabNavEvent.first
            selectedTab = tabNavEvent.second
        }
    }

    LaunchedEffect(sharedAudioUri, sharedAudioNonce) {
        val uri = sharedAudioUri ?: return@LaunchedEffect
        val shouldHandle = sharedAudioNonce == 0 || sharedAudioNonce != lastHandledAudioNonce
        if (shouldHandle) {
            if (sharedAudioNonce != 0) lastHandledAudioNonce = sharedAudioNonce
            selectedTab = BenchTab.LOOPER
            looperVm.importAudioUri(uri)
            onSharedUriHandled()
        }
    }
    BackHandler(enabled = selectedTab != BenchTab.TUNER) { selectedTab = BenchTab.TUNER }

    AdaptiveBenchScaffold(
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        modifier = modifier,
    ) {
        when (selectedTab) {
            BenchTab.TUNER -> {
                val st by tunerVm.uiState.collectAsStateWithLifecycle()
                TunerScreen(state = st, viewModel = tunerVm, modifier = Modifier.fillMaxSize())
            }
            BenchTab.METRONOME -> {
                val st by metronomeVm.uiState.collectAsStateWithLifecycle()
                MetronomeScreen(state = st, viewModel = metronomeVm, modifier = Modifier.fillMaxSize())
            }
            BenchTab.LOOPER -> {
                val st by looperVm.uiState.collectAsStateWithLifecycle()
                LooperScreen(state = st, viewModel = looperVm, modifier = Modifier.fillMaxSize())
            }
            BenchTab.SETTINGS -> {
                val st by settingsVm.uiState.collectAsStateWithLifecycle()
                SettingsScreen(state = st, viewModel = settingsVm, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun AdaptiveBenchScaffold(
    selectedTab: BenchTab,
    onSelectTab: (BenchTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = if (useRail) WindowInsets(0) else WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        BenchTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    Icon(tab.icon, contentDescription = stringResource(tab.contentDescriptionRes))
                                },
                                label = {
                                    Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelMedium)
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets =
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Vertical + WindowInsetsSides.Start,
                        ),
                    ) {
                        BenchTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    Icon(tab.icon, contentDescription = stringResource(tab.contentDescriptionRes))
                                },
                                label = {
                                    Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelMedium)
                                },
                            )
                        }
                    }
                }
                val contentModifier =
                    if (useRail) {
                        Modifier.weight(1f).fillMaxSize().windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End),
                        )
                    } else {
                        Modifier.fillMaxSize()
                    }
                Box(modifier = contentModifier) {
                    content()
                }
            }
        }
    }
}
