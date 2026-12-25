package com.vxmad.transport.core.designsystem.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A surface in the [accent] of a mode. */
@Composable
fun ModeSurface(
    accent: ModeAccent,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = accent.container,
        contentColor = accent.content,
        border = BorderStroke(1.dp, accent.border),
        content = content,
    )
}

@ThemePreviews
@Composable
private fun ModeSurfacePreview() {
    val accents = @Composable {
        with(MaterialTheme.modeColors) {
            listOf(
                "Metro" to metro,
                "Cercanías" to cercanias,
                "EMT" to emtBus,
                "Interurbano" to interurbanBus,
                "BiciMAD" to bikes,
            )
        }
    }
    TransporteMadridTheme {
        Surface {
            Column(
                modifier = Modifier.padding(Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                accents().forEach { (name, accent) ->
                    ModeSurface(accent) { Text(text = name, modifier = Modifier.padding(Spacing.small)) }
                }
            }
        }
    }
}
