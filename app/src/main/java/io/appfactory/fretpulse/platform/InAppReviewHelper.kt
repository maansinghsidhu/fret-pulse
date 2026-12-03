package io.appfactory.fretpulse.platform

import android.app.Activity

interface InAppReviewHelper {
    fun requestReviewIfEligible(activity: Activity)
}
