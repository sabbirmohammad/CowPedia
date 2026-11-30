package org.cowpedia.app

import org.cowpedia.app.data.farm.*
import org.junit.Assert.*
import org.junit.Test

class FarmInputTest {
    @Test fun parsesBengaliMeasurementsAndPhoneNumbers() {
        assertEquals(12.5, farmAmount("১২,৫")!!, 0.0)
        assertEquals("+8801700123456", normalizedDialNumber("+৮৮০ ১৭০০-১২৩৪৫৬"))
        assertTrue(validVetPhone("+৮৮০ ১৭০০-১২৩৪৫৬"))
    }

    @Test fun validatesDatesAndEventKinds() {
        assertTrue(validFarmDate("2024-02-29"))
        assertFalse(validFarmDate("2025-02-29"))
        assertFalse(validFarmEvent(FarmEventKind.WEIGHT, Double.POSITIVE_INFINITY, ""))
        assertFalse(validFarmEvent(FarmEventKind.REMINDER, null, " "))
        assertTrue(validFarmEvent(FarmEventKind.CALVING, null, ""))
    }
}
