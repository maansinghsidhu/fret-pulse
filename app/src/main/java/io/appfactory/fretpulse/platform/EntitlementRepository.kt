package io.appfactory.fretpulse.platform

import androidx.annotation.StringRes
import io.appfactory.fretpulse.R
import kotlinx.coroutines.flow.StateFlow

enum class AppTier {
    FREE,
    PRO,
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                FREE -> R.string.settings_tier_free_name
                PRO -> R.string.settings_tier_pro_name
            }
}

enum class EntitlementSource {
    DEFAULT_FREE,
    LOCAL_PREVIEW_UNLOCK,
    PLAY_BILLING,
    ;

    @get:StringRes
    val labelRes: Int
        get() =
            when (this) {
                DEFAULT_FREE -> R.string.entitlement_default_free
                LOCAL_PREVIEW_UNLOCK -> R.string.entitlement_local_preview
                PLAY_BILLING -> R.string.entitlement_play_billing
            }
}

/**
 * Single source of truth for Free vs Pro entitlements across the app.
 * UI & ViewModels read [tier] only, allowing full Free/Pro testing before
 * Google Play Billing is connected in `src/play/`.
 */
interface EntitlementRepository {
    val tier: StateFlow<AppTier>
    val source: StateFlow<EntitlementSource>
    val isBillingLive: Boolean

    suspend fun setPreviewTier(tier: AppTier)

    suspend fun refreshEntitlements()
}
