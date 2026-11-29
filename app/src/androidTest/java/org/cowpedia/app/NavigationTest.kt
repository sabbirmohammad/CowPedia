package org.cowpedia.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class NavigationTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun label(id: Int) = ui.activity.getString(id)
    private fun text(id: Int) = ui.onNodeWithText(label(id))
    private fun back() = ui.onNodeWithContentDescription(label(R.string.back)).performClick()

    @Test fun browseSearchTriageAndFarm() {
        text(R.string.disease).performScrollTo().performClick()
        text(R.string.search).performTextInput("xxxx")
        text(R.string.nomatch).assertExists()
        back()
        text(R.string.medicine).performScrollTo().performClick()
        text(R.string.oral).performClick()
        text(R.string.pending).assertExists()
        text(R.string.close).performClick()
        back()
        text(R.string.start).performClick()
        text(R.string.summary).assertIsNotEnabled()
        text(R.string.appetite).performClick()
        text(R.string.summary).performClick()
        text(R.string.vetnote).assertExists()
        back()
        text(R.string.farm).performScrollTo().performClick()
        text(R.string.save).assertIsNotEnabled()
        val animal = "Phase1-" + System.currentTimeMillis()
        text(R.string.animal).performTextInput(animal)
        text(R.string.note).performTextInput("Morning observation")
        text(R.string.save).performScrollTo().performClick()
        ui.waitUntil(5000) {
            ui.onAllNodes(hasText(label(R.string.animal)) and hasText(animal)).fetchSemanticsNodes().isEmpty()
        }
        text(R.string.save).assertIsNotEnabled()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(animal))
        ui.onNodeWithText(animal).assertIsDisplayed()
    }

    @Test fun switchLanguagesAndRetainAfterRecreation() {
        ui.onNodeWithContentDescription(label(R.string.settings)).performClick()
        ui.onNodeWithText("বাংলা").performClick()
        ui.onNodeWithText("অ্যাপের ভাষা").assertExists()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("অ্যাপের ভাষা").assertExists()
        ui.onNodeWithText("English").performClick()
        ui.onNodeWithText("App language").assertExists()
    }
}
