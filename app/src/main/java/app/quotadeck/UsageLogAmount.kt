package app.quotadeck

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

internal fun usageLogAmount(quota: Long?, unit: Double): String {
    if (quota == null || !unit.isFinite() || unit <= 0) return "—"
    val value = BigDecimal.valueOf(quota).divide(BigDecimal.valueOf(unit), 6, RoundingMode.HALF_UP)
    if (value.signum() == 0 && quota != 0L) return if (quota > 0) "< $0.000001" else "> -$0.000001"
    val format = DecimalFormat("#,##0.00####", DecimalFormatSymbols(Locale.US))
    return if (value.signum() < 0) "-$" + format.format(value.abs()) else "$" + format.format(value)
}
