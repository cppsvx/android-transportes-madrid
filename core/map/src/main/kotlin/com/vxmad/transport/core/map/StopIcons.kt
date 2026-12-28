package com.vxmad.transport.core.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import com.vxmad.transport.core.common.TransportMode
import com.vxmad.transport.core.designsystem.theme.ModeAccent
import kotlin.math.roundToInt

/** The name of the image of a mode is this and its position, like in [MODE_PROPERTY]. */
internal const val STOP_ICON_PREFIX = "stop-"

/** In dp, with the border. */
private const val ICON_SIZE = 24f
private const val GLYPH_SIZE = 14f
private const val BORDER_WIDTH = 1f

/** The images of the stops by their name: the logo of the network, or a disc of the colour of the mode with a bus. */
internal fun stopIcons(context: Context, colours: MapColours): Map<String, Bitmap> =
    colours.modes.entries.associate { (mode, accent) ->
        "$STOP_ICON_PREFIX${mode.ordinal}" to when (mode) {
            TransportMode.METRO -> logo(context, R.drawable.map_logo_metro)
            TransportMode.CERCANIAS -> logo(context, R.drawable.map_logo_cercanias)
            TransportMode.EMT_BUS, TransportMode.INTERURBAN_BUS -> disc(context, R.drawable.map_ic_bus, accent)
        }
    }

/** A logo keeps its own shape and colours, in both themes. */
private fun logo(context: Context, @DrawableRes logo: Int): Bitmap =
    checkNotNull(ContextCompat.getDrawable(context, logo)).toBitmap()
        .apply { density = context.resources.displayMetrics.densityDpi }

/** The disc and the vehicle are one image, so that a stop over another one hides both. */
private fun disc(context: Context, @DrawableRes glyph: Int, accent: ModeAccent): Bitmap {
    val metrics = context.resources.displayMetrics
    val size = (ICON_SIZE * metrics.density).roundToInt()
    val centre = size / 2f
    val bitmap = createBitmap(size, size).apply { density = metrics.densityDpi }
    val canvas = Canvas(bitmap)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = accent.content.toArgb()
    canvas.drawCircle(centre, centre, centre, paint)
    paint.color = accent.container.toArgb()
    canvas.drawCircle(centre, centre, centre - BORDER_WIDTH * metrics.density, paint)

    val margin = ((ICON_SIZE - GLYPH_SIZE) / 2 * metrics.density).roundToInt()
    checkNotNull(ContextCompat.getDrawable(context, glyph)).mutate().run {
        setTint(accent.content.toArgb())
        setBounds(margin, margin, size - margin, size - margin)
        draw(canvas)
    }
    return bitmap
}
