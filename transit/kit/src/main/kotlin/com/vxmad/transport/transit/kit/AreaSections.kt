package com.vxmad.transport.transit.kit

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.core.common.CercaniasArea
import com.vxmad.transport.core.designsystem.component.SectionHeader

/**
 * Puts [things] under the name of their area, in the order of the areas. First go those that are not of a single
 * one, such as an alert of the whole country. If nothing has an area, as in the other modes, there are no names.
 */
internal fun <T> LazyListScope.areaSections(
    things: List<T>,
    areaOf: (T) -> CercaniasArea?,
    content: LazyListScope.(List<T>) -> Unit,
) {
    val sections = things.groupBy(areaOf).toSortedMap(nullsFirst())
    sections.forEach { (area, ofArea) ->
        if (area != null || sections.size > 1) {
            item { SectionHeader(area?.label ?: stringResource(R.string.kit_several_areas)) }
        }
        content(ofArea)
    }
}
