package com.vxmad.transport.core.common

/** EMT line 27, from Embajadores to Plaza Castilla, as it is in the snapshot of 2026-12-26. */
internal fun emtLine27(): String =
    checkNotNull(PolylineEncoder::class.java.getResource("/shapes/emt27.txt")).readText().trim()
