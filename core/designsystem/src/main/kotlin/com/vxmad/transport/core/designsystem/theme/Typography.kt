package com.vxmad.transport.core.designsystem.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.vxmad.transport.core.designsystem.R

/** One variable font file for every weight. Its licence is in `assets/licenses`. */
private val Jost = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.jost,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/** The type scale, from the largest style to the smallest. Read it from `MaterialTheme.typography`. */
internal val TransportTypography = Typography(
    displayLarge = jost(size = 57, lineHeight = 64),
    displayMedium = jost(size = 45, lineHeight = 52),
    displaySmall = jost(size = 36, lineHeight = 44),
    headlineLarge = jost(size = 32, lineHeight = 40),
    headlineMedium = jost(size = 28, lineHeight = 36),
    headlineSmall = jost(size = 24, lineHeight = 32),
    titleLarge = jost(size = 22, lineHeight = 28, weight = FontWeight.Medium),
    titleMedium = jost(size = 18, lineHeight = 24, weight = FontWeight.Medium),
    titleSmall = jost(size = 16, lineHeight = 22, weight = FontWeight.Medium),
    bodyLarge = jost(size = 17, lineHeight = 24),
    bodyMedium = jost(size = 15, lineHeight = 20),
    bodySmall = jost(size = 13, lineHeight = 18),
    labelLarge = jost(size = 15, lineHeight = 20, weight = FontWeight.Medium),
    labelMedium = jost(size = 13, lineHeight = 18, weight = FontWeight.Medium),
    labelSmall = jost(size = 12, lineHeight = 16, weight = FontWeight.Medium),
)

private fun jost(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Jost,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

@ThemePreviews
@Preview(name = "Text at 200 %", fontScale = 2f, widthDp = 360, heightDp = 1500)
@Composable
private fun TypographyPreview() {
    TransporteMadridTheme {
        Surface {
            Column(modifier = Modifier.padding(Spacing.medium)) {
                with(MaterialTheme.typography) {
                    listOf(
                        displayLarge, displayMedium, displaySmall,
                        headlineLarge, headlineMedium, headlineSmall,
                        titleLarge, titleMedium, titleSmall,
                        bodyLarge, bodyMedium, bodySmall,
                        labelLarge, labelMedium, labelSmall,
                    )
                }.forEach { style -> Text(text = "Ángel Pingüiño 12:40", style = style) }
            }
        }
    }
}
