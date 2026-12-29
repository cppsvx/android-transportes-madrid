package com.vxmad.transport.transit.kit

import androidx.compose.ui.graphics.Color
import com.vxmad.transport.core.designsystem.theme.ModeAccent

private val MetroBlue = Color(0xFF005FA9)

/** Those of the signs of Metro. They are here because its open data does not have them. */
private val containers = mapOf(
    "1" to Color(0xFF67C0DD),
    "2" to Color(0xFFE0292F),
    "3" to Color(0xFFFDD700),
    "4" to Color(0xFFCF7700),
    "5" to Color(0xFF98BE13),
    "6" to Color(0xFFC0BAB0),
    "7" to Color(0xFFF19C0C),
    "8" to Color(0xFFEBA6C9),
    "9" to Color(0xFF9E2F8A),
    "10" to MetroBlue,
    "11" to Color(0xFF009739),
    "12" to Color(0xFFAF9F00),
    "R" to Color.White,
    // Those of the light metro are in the GTFS of CRTM.
    "ML1" to Color(0xFF3A7DDA),
    "ML2" to Color(0xFFA60084),
    "ML3" to Color(0xFFED1C24),
)

/** The lines whose sign has blue text. The white text of the others cannot always be read, so it is not used. */
private val linesWithBlueText = setOf("3", "R")

/** The accent of the line of Metro called [name], or null if it is not known. */
internal fun metroLineAccent(name: String, outline: Color): ModeAccent? = containers[name]?.let { container ->
    ModeAccent(
        container = container,
        content = if (name in linesWithBlueText) MetroBlue else contentColourOn(container),
        // The sign of R is white with a blue border.
        border = if (container == Color.White) MetroBlue else outline,
    )
}
