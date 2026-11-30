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
        text(R.string.copy_summary).performScrollTo().performClick()
        text(R.string.copied_summary).assertExists()
        back()
        text(R.string.appetite).assertIsOn()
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
        val list = ui.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText(label(R.string.search_records)))
        text(R.string.search_records).performTextInput("unmatched-" + animal)
        list.performScrollToNode(hasText(label(R.string.no_records_found)))
        text(R.string.no_records_found).assertIsDisplayed()
        list.performScrollToNode(hasText(label(R.string.search_records)))
        ui.onNodeWithContentDescription(label(R.string.clear_search)).performClick()
        list.performScrollToNode(hasText(animal))
        ui.onNodeWithText(animal).assertIsDisplayed().performClick()
        text(R.string.edit_record).performClick()
        val updated = "Afternoon observation"
        ui.onNode(hasText(label(R.string.note)) and hasAnyAncestor(isDialog())).performTextReplacement(updated)
        text(R.string.save_changes).performClick()
        ui.waitUntil(5000) {
            ui.onAllNodesWithText(label(R.string.save_changes)).fetchSemanticsNodes().isEmpty()
        }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(animal))
        ui.onNodeWithText(updated).assertIsDisplayed()
        ui.onNodeWithText(animal).performClick()
        text(R.string.delete_action).performClick()
        text(R.string.cancel).performClick()
        text(R.string.edit_record).assertExists()
        text(R.string.delete_action).performClick()
        text(R.string.delete_action).performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText(animal).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun organizerPreviewsNotesAndRequiresServerAccess() {
        text(R.string.start).performClick()
        text(R.string.appetite).performClick()
        text(R.string.summary).performClick()
        text(R.string.gemini_title).performScrollTo().performClick()
        text(R.string.gemini_privacy_title).assertExists()
        text(R.string.appetite).assertExists()
        text(R.string.gemini_send).performScrollTo().assertIsNotEnabled()
        back()
        text(R.string.vetnote).assertExists()
    }

    @Test fun navigateBetweenHomeLibraryAndFarmTabs() {
        ui.onNode(hasText(label(R.string.library_tab)) and hasClickAction()).performClick()
        text(R.string.disease).assertIsDisplayed()
        text(R.string.medicine).performClick()
        text(R.string.search).assertIsDisplayed()
        back()
        text(R.string.farm_tab).performClick()
        text(R.string.new_observation).assertIsDisplayed()
        text(R.string.home_tab).performClick()
        text(R.string.hero).assertIsDisplayed()
    }

    @Test fun switchLanguagesAndRetainAfterRecreation() {
        ui.onNodeWithContentDescription(label(R.string.settings)).performClick()
        ui.onNodeWithText("বাংলা").performClick()
        ui.onNodeWithText("অ্যাপের ভাষা").assertExists()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("অ্যাপের ভাষা").assertExists()
        ui.onNodeWithText("English").performClick()
        ui.onNodeWithText("App language").assertExists()
        text(R.string.theme_dark).performScrollTo().performClick()
        ui.activityRule.scenario.recreate()
        text(R.string.theme_dark).performScrollTo().assertIsSelected()
        text(R.string.theme_system).performScrollTo().performClick()
    }
}
