package com.vxmad.transport

import androidx.lifecycle.ViewModel
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.TransportModeRepository

/** Backs the placeholder screen until the navigation shell (F00-T3) replaces it. */
class TransportModesViewModel(repository: TransportModeRepository) : ViewModel() {
    val modes: List<TransportMode> = repository.modes
}
