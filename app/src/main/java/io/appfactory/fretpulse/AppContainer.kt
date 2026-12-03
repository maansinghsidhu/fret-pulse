package io.appfactory.fretpulse

import android.content.Context
import io.appfactory.fretpulse.data.local.FretPulseDatabase
import io.appfactory.fretpulse.data.prefs.UserPreferencesRepository
import io.appfactory.fretpulse.data.repository.PracticeRepository
import io.appfactory.fretpulse.platform.AccountAuthRepository
import io.appfactory.fretpulse.platform.CloudSyncRepository
import io.appfactory.fretpulse.platform.EntitlementRepository
import io.appfactory.fretpulse.platform.InAppReviewHelper
import io.appfactory.fretpulse.platform.LocalPreviewEntitlementRepository
import io.appfactory.fretpulse.platform.PlatformAccountAuthRepository
import io.appfactory.fretpulse.platform.PlatformCloudSyncRepository
import io.appfactory.fretpulse.platform.PlatformInAppReviewHelper
import io.appfactory.fretpulse.platform.audio.AudioDecoder
import io.appfactory.fretpulse.platform.audio.AudioLooperEngine
import io.appfactory.fretpulse.platform.audio.AudioRecordTunerSource
import io.appfactory.fretpulse.platform.audio.MetronomeAudioEngine
import io.appfactory.fretpulse.platform.audio.PracticeExporter
import io.appfactory.fretpulse.platform.audio.PracticeTransportBridge
import io.appfactory.fretpulse.platform.audio.ReferenceTonePlayer

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: FretPulseDatabase by lazy { FretPulseDatabase.getInstance(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val practiceRepository: PracticeRepository by lazy { PracticeRepository(appContext, database) }
    val entitlementRepository: EntitlementRepository by lazy { LocalPreviewEntitlementRepository(appContext) }
    val accountAuthRepository: AccountAuthRepository by lazy { PlatformAccountAuthRepository(appContext) }
    val cloudSyncRepository: CloudSyncRepository by lazy { PlatformCloudSyncRepository(appContext) }
    val inAppReviewHelper: InAppReviewHelper by lazy { PlatformInAppReviewHelper() }
    val audioDecoder: AudioDecoder by lazy { AudioDecoder(appContext) }
    val audioLooperEngine: AudioLooperEngine by lazy { AudioLooperEngine() }
    val metronomeAudioEngine: MetronomeAudioEngine by lazy { MetronomeAudioEngine(appContext) }
    val tunerSource: AudioRecordTunerSource by lazy { AudioRecordTunerSource() }
    val referenceTonePlayer: ReferenceTonePlayer by lazy { ReferenceTonePlayer() }
    val practiceExporter: PracticeExporter by lazy { PracticeExporter(appContext) }
    val practiceTransportBridge: PracticeTransportBridge by lazy { PracticeTransportBridge() }
}
