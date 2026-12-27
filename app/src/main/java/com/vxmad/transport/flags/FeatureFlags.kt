package com.vxmad.transport.flags

import kotlinx.coroutines.flow.StateFlow

/** A part of the app that can be hidden, such as one that is not finished. */
enum class FeatureFlag(
    /** What a release build has. It cannot be changed there. */
    val isOnByDefault: Boolean,
) {
    /** The tab of the favourites, which only says that it is not available yet. */
    FAVOURITES_TAB(isOnByDefault = true),

    /** The weather in Home. */
    HOME_WEATHER(isOnByDefault = true),
}

/** The flags that are on when nobody has changed them. */
internal val defaultFlags: Set<FeatureFlag> = FeatureFlag.entries.filter { it.isOnByDefault }.toSet()

/** Which parts of the app are visible. */
interface FeatureFlags {
    /** The flags that are on. */
    val on: StateFlow<Set<FeatureFlag>>
}
