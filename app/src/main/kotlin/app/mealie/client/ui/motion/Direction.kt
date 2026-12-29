package app.mealie.client.ui.motion

import android.text.TextUtils
import android.view.View
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

/** Leserichtung der Sprache, in der die App gerade erscheint. */
val reading: LayoutDirection
    get() =
        if (
            TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == View.LAYOUT_DIRECTION_RTL
        )
            LayoutDirection.Rtl
        else LayoutDirection.Ltr

/**
 * Vorzeichen für waagerechte Bewegungen: „weiter“ zeigt in Leserichtung nach vorn, im Arabischen
 * also nach links.
 */
val ahead: Int
    get() = if (reading == LayoutDirection.Rtl) -1 else 1

/** Linke Kante einer Fläche der Breite [w], die [x] vom Anfang der Zeile entfernt liegt. */
fun DrawScope.fromStart(x: Float, w: Float) =
    if (layoutDirection == LayoutDirection.Rtl) size.width - x - w else x

/**
 * Für Texte, die Menschen selbst geschrieben haben: Ein englisches Rezept liest sich auch in der
 * arabischen App von links, sonst landet der Punkt am falschen Ende. Bündig bleibt es trotzdem mit
 * allem drumherum.
 */
val TextStyle.written: TextStyle
    get() =
        copy(
            textDirection = TextDirection.Content,
            textAlign = if (reading == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left,
        )
