package com.vxmad.transport.core.data.settings

import com.vxmad.transport.core.common.CercaniasArea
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
    /** The last city that the user chose in the list of alerts. Null if they want all of them. */
    val alertsCity: CercaniasArea? = null,
)

enum class ThemeChoice {
    /** As the rest of the phone. */
    SYSTEM,
    LIGHT,
    DARK,
}
