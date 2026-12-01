package io.appfactory.fretpulse.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.ui.graphics.vector.ImageVector

enum class BenchTab(val label: String, val icon: ImageVector, val contentDescription: String) {
    TUNER("Tuner", Icons.Outlined.GraphicEq, "Instrument Tuner"),
    METRONOME("Pulse", Icons.Outlined.Speed, "Tap Tempo Metronome"),
    LOOPER("Looper", Icons.Outlined.Loop, "A-B Looper and Chord Lab"),
    SETTINGS("Bench", Icons.Outlined.Settings, "Bench Settings and Tier"),
}
