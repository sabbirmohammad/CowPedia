package org.cowpedia.app

import org.cowpedia.app.feature.triage.HandoffPrompt
import org.cowpedia.app.feature.triage.handoffSuggestions
import org.junit.Assert.assertEquals
import org.junit.Test

class HandoffSuggestionsTest {
    @Test fun ordersOnlyRelevantDocumentationPrompts() {
        assertEquals(listOf(HandoffPrompt.ONSET, HandoffPrompt.EATING, HandoffPrompt.MOVEMENT),
            handoffSuggestions(setOf("movement", "other", "eating")))
        assertEquals(listOf(HandoffPrompt.BEHAVIOR), handoffSuggestions(setOf("timing", "behavior")))
    }
}
