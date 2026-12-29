package app.mealie.client.ui.motion

import android.text.TextUtils
import android.view.View
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

/** Reading direction of the language the app currently shows. */
val reading: LayoutDirection
    get() =
        if (
            TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == View.LAYOUT_DIRECTION_RTL
        )
            LayoutDirection.Rtl
        else LayoutDirection.Ltr

/**
 * Sign for horizontal motion: "forward" points along the reading direction, so in Arabic it points
 * to the left.
 */
val ahead: Int
    get() = if (reading == LayoutDirection.Rtl) -1 else 1

/** Left edge of an area of width [w] that lies [x] away from the start of the line. */
fun DrawScope.fromStart(x: Float, w: Float) =
    if (layoutDirection == LayoutDirection.Rtl) size.width - x - w else x

/**
 * For text people wrote themselves: an English recipe reads from the left even in the Arabic app,
 * otherwise the full stop ends up on the wrong side. It still lines up with everything around it.
 */
val TextStyle.written: TextStyle
    get() =
        copy(
            textDirection = TextDirection.Content,
            textAlign = if (reading == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left,
        )
