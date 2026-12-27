package de.meinstundenplan.app.ui.plan

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactPlanTest {
    @Test fun fiveDaysFitNormalPhoneWidth() {
        assertEquals(64f, compactDayWidth(360f), 0.01f)
    }
    @Test fun narrowDisplaysKeepReadableMinimumWidth() {
        assertEquals(58f, compactDayWidth(240f), 0.01f)
    }
}
