package com.vxmad.transport

import androidx.lifecycle.ViewModel
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.data.TransportModeRepository

/** Backs the placeholder content of the Home tab. */
class TransportModesViewModel(repository: TransportModeRepository) : ViewModel() {
    val modes: List<TransportMode> = repository.modes
}
