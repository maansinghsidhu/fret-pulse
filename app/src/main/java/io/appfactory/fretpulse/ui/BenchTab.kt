package io.appfactory.fretpulse.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.ui.graphics.vector.ImageVector
import io.appfactory.fretpulse.R

enum class BenchTab(val label: String, val icon: ImageVector, val contentDescription: String) {
    TUNER("Tuner", Icons.Outlined.GraphicEq, "Instrument Tuner"),
    METRONOME("Pulse", Icons.Outlined.Speed, "Tap Tempo Metronome"),
    LOOPER("Looper", Icons.Outlined.Loop, "A-B Looper and Chord Lab"),
    SETTINGS("Bench", Icons.Outlined.Settings, "Bench Settings and Tier"),
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                TUNER -> R.string.nav_tuner
                METRONOME -> R.string.nav_metronome
                LOOPER -> R.string.nav_looper
                SETTINGS -> R.string.nav_settings
            }

    @get:StringRes
    val contentDescriptionRes: Int
        get() =
            when (this) {
                TUNER -> R.string.nav_tuner_cd
                METRONOME -> R.string.nav_metronome_cd
                LOOPER -> R.string.nav_looper_cd
                SETTINGS -> R.string.nav_settings_cd
            }
}
