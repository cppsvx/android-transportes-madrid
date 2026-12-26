package com.vxmad.transport.core.common

/** Where the phone is. It must not leave it (docs/DECISIONS.md, D6). */
data class UserLocation(
    val place: GeoPoint,
    /** The phone is probably not further than this from [place]. Null if it does not say. */
    val accuracyMetres: Float?,
)
