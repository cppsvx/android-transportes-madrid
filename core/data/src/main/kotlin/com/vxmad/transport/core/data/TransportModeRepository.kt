package com.vxmad.transport.core.data

import com.vxmad.transport.core.common.TransportMode

/** The transport modes the app covers. A fixed list until the data pipeline (F02) exists. */
class TransportModeRepository {
    val modes: List<TransportMode> = TransportMode.entries
}
