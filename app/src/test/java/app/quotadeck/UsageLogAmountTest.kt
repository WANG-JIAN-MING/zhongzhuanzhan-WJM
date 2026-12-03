package app.quotadeck

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageLogAmountTest {
    @Test fun moyuuSmallChargeIsNotDisplayedAsZero() {
        assertEquals("$0.001758", usageLogAmount(879, 500_000.0))
        assertEquals("$0.000002", usageLogAmount(1, 500_000.0))
        assertEquals("$0.00", usageLogAmount(0, 500_000.0))
    }

    @Test fun preservesLargeQuotasAndAtLeastTwoDecimals() {
        assertEquals("$1.50", usageLogAmount(750_000, 500_000.0))
        assertEquals("$18,014,398,509.481986", usageLogAmount(9007199254740993, 500_000.0))
        assertEquals("-$0.001758", usageLogAmount(-879, 500_000.0))
    }

    @Test fun distinguishesMissingAndBelowDisplayPrecision() {
        assertEquals("—", usageLogAmount(null, 500_000.0))
        assertEquals("—", usageLogAmount(1, Double.NaN))
        assertEquals("< $0.000001", usageLogAmount(1, 10_000_000.0))
    }
}
