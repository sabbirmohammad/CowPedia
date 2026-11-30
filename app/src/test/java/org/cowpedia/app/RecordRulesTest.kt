package org.cowpedia.app

import org.cowpedia.app.data.farm.RecordRules
import org.junit.Assert.*
import org.junit.Test

class RecordRulesTest {
    @Test fun rejectsMissingFields() {
        assertFalse(RecordRules.valid(" \n", "note"))
        assertFalse(RecordRules.valid("tag", "\t"))
    }
    @Test fun acceptsBengaliText() {
        assertTrue(RecordRules.valid("গাভী ৩", "সকালের পর্যবেক্ষণ"))
    }
    @Test fun enforcesBothLimits() {
        assertTrue(RecordRules.valid("a".repeat(80), "b".repeat(1000)))
        assertFalse(RecordRules.valid("a".repeat(81), "note"))
        assertFalse(RecordRules.valid("a", "b".repeat(1001)))
    }
}
