package org.cowpedia.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class TextbookNavigationTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun searchesBengaliSignsAndUsesInteractiveLessonOffline() {
        fun label(id: Int) = ui.activity.getString(id)
        fun button(id: Int) = ui.onNode(hasText(label(id)) and hasClickAction())
        button(R.string.library_tab).performClick()
        val search = ui.onNode(hasText(label(R.string.lesson_search)) and hasSetTextAction())
        ui.waitUntil(5000) { ui.onAllNodes(hasText(label(R.string.lesson_search)) and hasSetTextAction())
            .fetchSemanticsNodes().isNotEmpty() }
        search.performTextReplacement("CAT-001 ফোসকা")
        ui.onNode(hasText("Foot-and-mouth disease (FMD)") and hasClickAction()).performClick()
        button(R.string.lesson_show_takeaway).performScrollTo().performClick()
        ui.onNodeWithText(label(R.string.lesson_takeaway)).performScrollTo().assertIsDisplayed()
        button(R.string.study_signs).performClick()
        ui.onNodeWithText("Excess salivation").assertExists()
        button(R.string.lesson_care).performClick()
        ui.onNodeWithText("On suspicion", substring = true).assertExists()
        button(R.string.lesson_visuals).performClick()
        ui.onNodeWithContentDescription(label(R.string.lesson_art_17)).assertIsDisplayed()
        button(R.string.lesson_save).performClick()
        ui.onNodeWithContentDescription(label(R.string.back)).performClick()
        button(R.string.lesson_saved).performScrollTo().performClick()
        ui.onNode(hasText("Foot-and-mouth disease (FMD)") and hasClickAction()).performClick()
        button(R.string.lesson_unsave).performClick()
        ui.onNodeWithContentDescription(label(R.string.back)).performClick()
        button(R.string.lesson_ready).performScrollTo().performClick()
        search.performTextReplacement("CAT-০০৬")
        val indexEntry = hasText("Infectious bovine rhinotracheitis (IBR)") and hasClickAction()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(indexEntry)
        ui.onNode(indexEntry).performClick()
        button(R.string.study_signs).performClick()
        ui.onNodeWithText("Red nose").assertExists()
    }
}
