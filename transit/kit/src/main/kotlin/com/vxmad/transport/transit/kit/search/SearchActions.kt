package com.vxmad.transport.transit.kit.search

import com.vxmad.transport.core.common.Stop

/** What the user can do in the search, below the text field. */
internal class SearchActions(
    val onRecentClick: (String) -> Unit,
    val onDownload: () -> Unit,
    val onOpenStop: (Stop) -> Unit,
    val onToggleFavourite: (Stop) -> Unit,
    /** Null hides the button. */
    val onShowOnMap: ((Stop) -> Unit)?,
)
