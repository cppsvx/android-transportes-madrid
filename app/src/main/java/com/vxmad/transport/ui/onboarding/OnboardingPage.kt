package com.vxmad.transport.ui.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.vxmad.transport.R
import com.vxmad.transport.transit.kit.R as KitR

/** What a new user should know. It only explains: Android asks for the location when a screen needs it. */
internal enum class OnboardingPage(
    @param:StringRes val titleRes: Int,
    @param:StringRes val textRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    APP(R.string.onboarding_app_title, R.string.onboarding_app, R.drawable.ic_home),
    DATA(R.string.onboarding_data_title, R.string.onboarding_data, KitR.drawable.kit_ic_live),
    LOCATION(KitR.string.kit_location_why_title, R.string.onboarding_location, KitR.drawable.kit_ic_my_location),
    NOTIFICATIONS(
        R.string.onboarding_notifications_title,
        R.string.onboarding_notifications,
        KitR.drawable.kit_ic_alert,
    ),
}
