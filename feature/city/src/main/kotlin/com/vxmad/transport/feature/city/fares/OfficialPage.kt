package com.vxmad.transport.feature.city.fares

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.vxmad.transport.core.common.fares.FareSource
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.feature.city.R
import com.vxmad.transport.transit.kit.formatDate
import com.vxmad.transport.transit.kit.R as KitR

/** A page of an operator with its fares, and the day when somebody compared them with those of the app. */
@Composable
internal fun OfficialPage(source: FareSource, onOpen: (url: String) -> Unit, modifier: Modifier = Modifier) {
    val url = fareText(source.url)
    ListCell(
        title = fareText(source.name),
        modifier = modifier,
        subtitle = stringResource(R.string.fares_checked, formatDate(source.checkedOn)),
        trailing = { Icon(painterResource(KitR.drawable.kit_ic_chevron_right), contentDescription = null) },
        onClick = { onOpen(url) },
    )
}

/** In the browser of the phone. */
internal fun Context.openPage(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.fares_page_failed, Toast.LENGTH_LONG).show()
    }
}
