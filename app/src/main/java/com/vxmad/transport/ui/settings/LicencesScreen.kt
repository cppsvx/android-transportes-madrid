package com.vxmad.transport.ui.settings

import android.content.res.AssetManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.vxmad.transport.R
import com.vxmad.transport.core.designsystem.component.ListCell
import com.vxmad.transport.core.designsystem.component.SectionHeader
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.ScreenHeader
import com.vxmad.transport.ui.DataCredits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The software of others that is inside the app. [asset] is the text of its licence, which must go with it. */
private enum class Software(
    @param:StringRes val nameRes: Int,
    @param:StringRes val licenceRes: Int,
    val asset: String,
) {
    LIBRARIES(R.string.licences_libraries, R.string.licences_apache, "licenses/apache-2.0.txt"),
    MAPLIBRE(R.string.licences_maplibre, R.string.licences_bsd, "licenses/maplibre-BSD-2-Clause.txt"),
    JOST(R.string.licences_jost, R.string.licences_ofl, "licenses/jost-OFL.txt"),
}

/** Who publishes the data, and the licences of the open-source software. A tap on one opens its text. */
@Composable
fun LicencesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf<Software?>(null) }
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.licences_title), onBack = onBack)
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            DataCredits()
            SectionHeader(stringResource(R.string.licences_software))
            Software.entries.forEach { software ->
                ListCell(
                    title = stringResource(software.nameRes),
                    subtitle = stringResource(software.licenceRes),
                    onClick = { open = if (open == software) null else software },
                )
                if (open == software) LicenceText(software.asset)
            }
        }
    }
}

@Composable
private fun LicenceText(asset: String) {
    val assets = LocalContext.current.assets
    val text by produceState(initialValue = "", asset) { value = assets.readText(asset) }
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

private suspend fun AssetManager.readText(name: String) =
    withContext(Dispatchers.IO) { open(name).bufferedReader().use { it.readText() } }
