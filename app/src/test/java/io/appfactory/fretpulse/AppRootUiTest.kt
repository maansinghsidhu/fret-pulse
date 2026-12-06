package io.appfactory.fretpulse

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.appfactory.fretpulse.domain.model.ThemeMode
import io.appfactory.fretpulse.platform.AccountState
import io.appfactory.fretpulse.platform.AppTier
import io.appfactory.fretpulse.platform.DistributionInfo
import io.appfactory.fretpulse.ui.AppRoot
import io.appfactory.fretpulse.ui.theme.FretPulseTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppRootUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appRoot_lightTheme_navigatesAllTabsAndUnlocksProPreview() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val container = AppContainer(context)
        runBlocking { container.entitlementRepository.setPreviewTier(AppTier.FREE) }

        composeRule.setContent {
            FretPulseTheme(themeMode = ThemeMode.LIGHT) {
                AppRoot(container = container)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Luthier Tuner").assertIsDisplayed()
        composeRule.onAllNodesWithText("Guitar Standard").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Start Live Mic Tuner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("0¢ Lock").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("IN TUNE LOCK", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("IN TUNE LOCK", substring = true).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Pulse").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pulse Metronome").assertIsDisplayed()
        composeRule.onNodeWithText("7/8").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("TAP TEMPO").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("START PULSE").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Looper").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("A-B Practice Looper").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Play Loop").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Play Loop").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Jump A").performScrollTo().assertIsDisplayed()

        composeRule.onAllNodesWithText("Try Pro").onFirst().performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Analyze").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Analyze").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Chord", substring = true).onFirst().performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("HPSS Focus Isolator & Speed-Ramp").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("WAV Loop").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Bench").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bench Settings").assertIsDisplayed()
        composeRule.onNodeWithText("FREE Tier").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("PRO Preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Export JSON").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun appRoot_darkTheme_rendersTunerAndTabsCleanly() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val container = AppContainer(context)

        composeRule.setContent {
            FretPulseTheme(themeMode = ThemeMode.DARK) {
                AppRoot(container = container)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Luthier Tuner").assertIsDisplayed()
        composeRule.onAllNodesWithText("Guitar Standard").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Start Live Mic Tuner").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Bench").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bench Settings").assertIsDisplayed()
    }

    @Test
    fun appRoot_exercisesMetronomeAndLooperInteractions() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val container = AppContainer(context)
        runBlocking { container.entitlementRepository.setPreviewTier(AppTier.FREE) }

        composeRule.setContent {
            FretPulseTheme(themeMode = ThemeMode.LIGHT) {
                AppRoot(container = container)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Pulse").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pulse Metronome").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Beat 1 accent", substring = true).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription("Beat 1 accent Medium").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("+5").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("105").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("105").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("7/8").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("BPM · Moderato (7/8)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("BPM · Moderato (7/8)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("TAP TEMPO").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("1 taps").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("1 taps").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Looper").performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Set A").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Set A").performScrollTo().performClick()
        composeRule.onNodeWithText("-5%").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("0.95x (95%)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("0.95x (95%)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("+1 st").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("0").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Try Pro").onFirst().performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Analyze").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Analyze").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("Detected ", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Save Song Practice Preset").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Saved practice preset").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Saved practice preset").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun appRoot_exercisesSettingsAndAccountInteractions() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val container = AppContainer(context)
        runBlocking { container.entitlementRepository.setPreviewTier(AppTier.FREE) }

        composeRule.setContent {
            FretPulseTheme(themeMode = ThemeMode.LIGHT) {
                AppRoot(container = container)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Bench").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PRO Preview").performScrollTo().performClick()
        composeRule.onNodeWithText("Bakelite").performScrollTo().performClick()
        composeRule.onNodeWithText("Export JSON").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Local JSON Backup").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Local JSON Backup").assertIsDisplayed()
        composeRule.onNodeWithText("Copy Full JSON").performClick()
        composeRule.onNodeWithText("Copied JSON").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Privacy Policy").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("FretPulse Privacy Policy").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("FretPulse Privacy Policy").assertIsDisplayed()
        composeRule.onNodeWithText("Open Online Privacy Policy").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.waitForIdle()

        if (!DistributionInfo.IS_FOSS) {
            composeRule.onNodeWithText("Sign In (Optional Cloud Sync)").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Delete Account").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Delete Account").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Delete Account & Cloud Data?").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithText("Delete Account Portal").onLast().assertIsDisplayed()
            composeRule.onNodeWithText("Delete Permanently").performClick()
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("Account and cloud data deleted.").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Account and cloud data deleted.").performScrollTo().assertIsDisplayed()
            org.junit.Assert.assertTrue(container.accountAuthRepository.accountState.value is AccountState.SignedOut)
        }
    }
}
