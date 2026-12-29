package app.mealie.client.ui.screens

import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.layout.size
import java.util.Locale

private val ServerSize = Regex("""(\d+(?:\.\d+)?) (bytes|KB|MB|GB|TB)""")

/**
 * Mealie sends sizes as finished text, always written the English way ("5.14 MB"). This writes them
 * the way the app's language does, such as "5,14 MB" or "5,14 Mo". Anything else stays as it is.
 */
internal fun localSize(size: String): String {
    val (number, unit) = ServerSize.matchEntire(size.trim())?.destructured ?: return size
    val locale = Locale.getDefault()
    val digits =
        NumberFormat.getInstance(locale).apply {
            isGroupingUsed = false
            maximumFractionDigits = 2
        }
    val measure =
        when (unit) {
            "KB" -> MeasureUnit.KILOBYTE
            "MB" -> MeasureUnit.MEGABYTE
            "GB" -> MeasureUnit.GIGABYTE
            "TB" -> MeasureUnit.TERABYTE
            else -> MeasureUnit.BYTE
        }
    return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT, digits)
        .format(Measure(number.toDouble(), measure))
}
