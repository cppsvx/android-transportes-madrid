package com.vxmad.transport

import com.vxmad.transport.core.data.refresh.RefreshState

/** The first download of the timetables, which the app needs to work without a connection. */
data class Preload(val downloaded: Int, val total: Int, val step: PreloadStep)

enum class PreloadStep {
    RUNNING,

    /** It starts by itself with Wi-Fi, and enough battery and storage. */
    NEEDS_WIFI,

    /** As [NEEDS_WIFI], but any network is good. */
    NEEDS_NETWORK,

    /** The user asked for it, and it starts as soon as it can: see [RefreshState.WAITING]. */
    WAITING,
    FAILED,
}

/** Null if there is nothing left to download, or while it is not known. */
fun preloadOf(modes: List<ModeUiState>): Preload? {
    val missing = modes.filter { it.isMissing }
    if (missing.isEmpty() || modes.any { it.status == null || it.refresh == null }) return null
    val step = when {
        missing.any { it.refresh == RefreshState.RUNNING } -> PreloadStep.RUNNING
        missing.any { it.refresh == RefreshState.WAITING } -> PreloadStep.WAITING
        missing.any { it.status?.hasLastUpdateFailed == true } -> PreloadStep.FAILED
        missing.any { it.usesMobileData } -> PreloadStep.NEEDS_NETWORK
        else -> PreloadStep.NEEDS_WIFI
    }
    return Preload(downloaded = modes.size - missing.size, total = modes.size, step = step)
}
