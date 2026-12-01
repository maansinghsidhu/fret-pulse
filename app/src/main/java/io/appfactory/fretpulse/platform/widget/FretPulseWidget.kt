package io.appfactory.fretpulse.platform.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.appfactory.fretpulse.MainActivity
import io.appfactory.fretpulse.data.local.FretPulseDatabase
import io.appfactory.fretpulse.domain.model.PracticeStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resizable Jetpack Glance Home Screen Widget showing Practice Streak, Total Minutes,
 * Last Tuned Note, and instant 1-tap Tuner & Looper launch buttons.
 */
class FretPulseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stats =
            withContext(Dispatchers.IO) {
                runCatching {
                    val entity = FretPulseDatabase.getInstance(context).practiceStatsDao().getStats()
                    if (entity != null) {
                        PracticeStats(
                            currentStreakDays = entity.currentStreakDays,
                            longestStreakDays = entity.longestStreakDays,
                            totalPracticeMinutes = entity.totalPracticeMinutes,
                            totalSessions = entity.totalSessions,
                            lastPracticeDate = entity.lastPracticeDate,
                            lastTunedNote = entity.lastTunedNote,
                        )
                    } else {
                        PracticeStats()
                    }
                }.getOrDefault(PracticeStats())
            }

        val tunerIntent =
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_TUNER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val looperIntent =
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_LOOPER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

        provideContent {
            GlanceTheme {
                FretPulseWidgetCard(
                    stats = stats,
                    tunerIntent = tunerIntent,
                    looperIntent = looperIntent,
                )
            }
        }
    }
}

@Composable
private fun FretPulseWidgetCard(stats: PracticeStats, tunerIntent: Intent, looperIntent: Intent) {
    val bg = ColorProvider(day = Color(0xFFF7F4EC), night = Color(0xFF131417))
    val panel = ColorProvider(day = Color(0xFFEAE4D6), night = Color(0xFF20232A))
    val ink = ColorProvider(day = Color(0xFF181715), night = Color(0xFFF2EFE7))
    val muted = ColorProvider(day = Color(0xFF5A564E), night = Color(0xFFB3AEA1))
    val amber = ColorProvider(day = Color(0xFF9A4206), night = Color(0xFFF59E0B))
    val emerald = ColorProvider(day = Color(0xFF046C4E), night = Color(0xFF34D399))
    val white = ColorProvider(Color.White, Color(0xFF181715))

    Column(
        modifier = GlanceModifier.fillMaxSize().background(bg).cornerRadius(16.dp).padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "FretPulse Bench",
                    style = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    text = "${stats.currentStreakDays}d streak · ${stats.totalPracticeMinutes}m practiced",
                    style = TextStyle(color = muted, fontSize = 11.sp),
                    maxLines = 1,
                )
            }
            Box(
                modifier =
                GlanceModifier
                    .background(panel)
                    .cornerRadius(8.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Last: ${stats.lastTunedNote}",
                    style = TextStyle(color = emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Box(
                modifier =
                GlanceModifier
                    .defaultWeight()
                    .background(amber)
                    .cornerRadius(10.dp)
                    .padding(vertical = 10.dp, horizontal = 8.dp)
                    .clickable(actionStartActivity(tunerIntent)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Quick Tuner",
                    style = TextStyle(color = white, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Box(
                modifier =
                GlanceModifier
                    .defaultWeight()
                    .background(panel)
                    .cornerRadius(10.dp)
                    .padding(vertical = 10.dp, horizontal = 8.dp)
                    .clickable(actionStartActivity(looperIntent)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "A-B Looper",
                    style = TextStyle(color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
        }
    }
}

class FretPulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FretPulseWidget()
}

object FretPulseWidgetUpdater {
    suspend fun refreshAll(context: Context) {
        try {
            FretPulseWidget().updateAll(context.applicationContext)
        } catch (_: IllegalStateException) {
            // Safe no-op in Robolectric / headless unit tests
        } catch (_: IllegalArgumentException) {
            // Host widget provider unavailable
        } catch (_: SecurityException) {
            // Launcher widget permission restricted
        }
    }
}
