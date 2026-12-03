package io.appfactory.fretpulse.platform

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Play-flavor Google Play In-App Review helper backed by Play Core Review API.
 */
class PlatformInAppReviewHelper : InAppReviewHelper {
    override fun requestReviewIfEligible(activity: Activity) {
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                manager.launchReviewFlow(activity, task.result)
            }
        }
    }
}
