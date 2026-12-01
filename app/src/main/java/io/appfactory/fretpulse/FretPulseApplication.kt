package io.appfactory.fretpulse

import android.app.Application
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FretPulseApplication : Application() {
    val appContainer: AppContainer by lazy { AppContainer(applicationContext) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (!Build.FINGERPRINT.contains("robolectric", ignoreCase = true)) {
            appScope.launch {
                runCatching { appContainer.practiceRepository.ensureSeeded() }
            }
        }
    }
}
