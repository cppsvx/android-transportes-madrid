package com.vxmad.transport.core.data.settings

import com.vxmad.transport.core.common.TransportMode

/** What the app remembers of the choices of the user, apart from their favourites. */
data class Settings(
    /** The user saw the introduction, or skipped it. */
    val isOnboardingDone: Boolean = false,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** The mode that goes first. Null if the user has none. */
    val defaultMode: TransportMode? = null,
    /** Whether the timetables, which are large, are also downloaded with mobile data. */
    val usesMobileData: Boolean = false,
)

enum class ThemeChoice {
    /** As the rest of the phone. */
    SYSTEM,
    LIGHT,
    DARK,
}
