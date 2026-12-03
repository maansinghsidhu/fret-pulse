package io.appfactory.fretpulse.platform

import android.app.Activity

/**
 * Zero-GMS no-op In-App Review helper for FOSS builds (F-Droid / GitHub Releases).
 */
class PlatformInAppReviewHelper : InAppReviewHelper {
    override fun requestReviewIfEligible(activity: Activity) = Unit
}
