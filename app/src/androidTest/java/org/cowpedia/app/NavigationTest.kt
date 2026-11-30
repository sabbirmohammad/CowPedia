package org.cowpedia.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class NavigationTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun label(id: Int) = ui.activity.getString(id)
    private fun text(id: Int) = ui.onNodeWithText(label(id))
    private fun farmItem(id: Int): SemanticsNodeInteraction {
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label(id)))
        return text(id)
    }
    private fun farmInput(id: Int): SemanticsNodeInteraction {
        val field = hasText(label(id)) and hasSetTextAction()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(field)
        return ui.onNode(field)
    }
    private fun back() = ui.onNodeWithContentDescription(label(R.string.back)).performClick()

    @Test fun browseSearchTriageAndFarm() {
        text(R.string.disease).performScrollTo().performClick()
        val search = ui.onNode(hasText(label(R.string.lesson_search)) and hasSetTextAction())
        ui.waitUntil(5000) { ui.onAllNodes(hasText(label(R.string.lesson_search)) and hasSetTextAction())
            .fetchSemanticsNodes().isNotEmpty() }
        search.performTextReplacement("xxxx")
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
        farmItem(R.string.save).assertIsNotEnabled()
        val animal = "Phase1-" + System.currentTimeMillis()
        farmInput(R.string.animal).performTextReplacement(animal)
        farmInput(R.string.note).performTextReplacement("Morning observation")
        farmItem(R.string.save).performClick()
        ui.waitUntil(5000) {
            ui.onAllNodes(hasText(label(R.string.animal)) and hasText(animal)).fetchSemanticsNodes().isEmpty()
        }
        farmItem(R.string.save).assertIsNotEnabled()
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
        text(R.string.smart_suggestions).performScrollTo().assertIsDisplayed()
        text(R.string.gemini_title).performScrollTo().performClick()
        text(R.string.gemini_privacy_title).assertExists()
        text(R.string.appetite).assertExists()
        text(R.string.gemini_send).performScrollTo().assertIsNotEnabled()
        back()
        text(R.string.vetnote).assertExists()
    }

    @Test fun navigateBetweenHomeLibraryAndFarmTabs() {
        ui.onNode(hasText(label(R.string.library_tab)) and hasClickAction()).performClick()
        val search = ui.onNode(hasText(label(R.string.lesson_search)) and hasSetTextAction())
        ui.waitUntil(5000) { ui.onAllNodes(hasText(label(R.string.lesson_search)) and hasSetTextAction())
            .fetchSemanticsNodes().isNotEmpty() }
        search.performTextReplacement("CAT-078")
        ui.onNode(hasText(label(R.string.study_mastitis)) and hasClickAction()).performClick()
        ui.onNode(hasText(label(R.string.study_signs)) and hasClickAction()).performClick()
        ui.onNode(hasText(label(R.string.study_medicine_doses)) and hasClickAction()).performClick()
        text(R.string.lesson_dose_status).performScrollTo().assertIsDisplayed()
        ui.onNode(hasText(label(R.string.lesson_visuals)) and hasClickAction()).performClick()
        ui.onNodeWithContentDescription(label(R.string.study_mastitis_photo)).performScrollTo().assertExists()
        back()
        search.performTextReplacement("")
        ui.waitForIdle()
        val medicine = hasText(label(R.string.medicine)) and hasClickAction()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(medicine)
        ui.onNode(medicine).performClick()
        text(R.string.search).assertIsDisplayed()
        back()
        text(R.string.farm_tab).performClick()
        text(R.string.new_observation).assertIsDisplayed()
        text(R.string.home_tab).performClick()
        text(R.string.hero).assertIsDisplayed()
    }

    @Test fun cattleTimelineIncludesNewAndLinkedObservations() {
        val tag = "Tag-" + System.currentTimeMillis()
        val legacy = "Old-" + tag
        val legacyNote = "Earlier note " + tag
        val newNote = "Profile note " + tag
        text(R.string.farm_tab).performClick()
        farmInput(R.string.animal).performTextReplacement(legacy)
        farmInput(R.string.note).performTextReplacement(legacyNote)
        farmItem(R.string.save).performClick()
        ui.waitUntil(5000) {
            ui.onAllNodes(hasText(label(R.string.animal)) and hasText(legacy)).fetchSemanticsNodes().isEmpty()
        }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label(R.string.cattle_profiles)))
        text(R.string.cattle_profiles).performClick()
        text(R.string.add_cattle).performClick()
        text(R.string.cattle_tag).performTextInput(tag)
        text(R.string.save_cattle).performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText(tag).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(tag).performClick()
        farmInput(R.string.note).performTextReplacement(newNote)
        farmItem(R.string.save).performClick()
        ui.waitUntil(5000) {
            ui.onAllNodes(hasText(label(R.string.note)) and hasText(newNote)).fetchSemanticsNodes().isEmpty()
        }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(newNote))
        ui.onNodeWithText(newNote).assertIsDisplayed()
        back()
        back()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(legacy))
        ui.onNodeWithText(legacy).performClick()
        text(R.string.link_to_cattle).performClick()
        ui.onNode(hasText(tag) and hasAnyAncestor(isDialog())).performClick()
        text(R.string.link_observation).performClick()
        ui.waitUntil(5000) { ui.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label(R.string.cattle_profiles)))
        text(R.string.cattle_profiles).performClick()
        ui.onNodeWithText(tag).performClick()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(legacyNote))
        ui.onNodeWithText(legacyNote).assertIsDisplayed()
        farmItem(R.string.farm_vet_report).performClick()
        text(R.string.farm_report_preview).performClick()
        val firstPageLabel = ui.activity.getString(R.string.farm_report_page, 1, 1)
        ui.waitUntil(10000) { ui.onAllNodesWithContentDescription(firstPageLabel).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription(firstPageLabel).assertIsDisplayed()
        text(R.string.farm_report_zoom).performClick()
        text(R.string.farm_report_fit).assertIsDisplayed().performClick()
        text(R.string.share_farm_report).assertIsEnabled()
        ui.onNode(hasText(label(R.string.close)) and hasAnyAncestor(isDialog())).performClick()
        farmItem(R.string.archive_cattle).performClick()
        ui.onNode(hasText(label(R.string.archive_cattle)) and hasAnyAncestor(isDialog()) and hasClickAction()).performClick()
        ui.waitUntil(5000) { ui.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        farmItem(R.string.archived_description).assertIsDisplayed()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(legacyNote))
        ui.onNodeWithText(legacyNote).assertIsDisplayed()
    }

    @Test fun addsFarmAndCreatesCattleInSelectedFarm() {
        val name = "Farm-" + System.currentTimeMillis()
        val tag = "Cow-" + System.currentTimeMillis()
        text(R.string.farm_tab).performClick()
        farmItem(R.string.cattle_profiles).performClick()
        farmItem(R.string.add_farm).performClick()
        text(R.string.farm_name).performTextInput(name)
        text(R.string.save_farm).performClick()
        val all = ui.activity.getString(R.string.farm_selector, label(R.string.farm_all))
        ui.waitUntil(5000) { ui.onAllNodesWithText(all).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(all).performClick()
        ui.onNodeWithText(name).performClick()
        farmItem(R.string.add_cattle).performClick()
        text(R.string.cattle_tag).performTextInput(tag)
        text(R.string.save_cattle).performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText(tag).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(tag))
        ui.onNodeWithText(tag).performClick()
        ui.onNodeWithText(name).assertIsDisplayed()
    }

    @Test fun savesVetContactFromFarmTools() {
        text(R.string.farm_tools).performScrollTo().performClick()
        text(R.string.farm_vet).performClick()
        text(R.string.cattle_name_optional).performTextInput("Dr Karim")
        text(R.string.farm_vet_phone).performTextInput("+8801700000000")
        text(R.string.save_vet).performScrollTo().performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText(label(R.string.dial_vet)).fetchSemanticsNodes().isNotEmpty() }
        text(R.string.dial_vet).performScrollTo().assertIsDisplayed()
        text(R.string.farm_backup).performClick()
        text(R.string.export_farm_backup).performScrollTo().assertIsDisplayed()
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
        text(R.string.language_from_device).performScrollTo().performClick()
        ui.activityRule.scenario.recreate()
        text(R.string.language_from_device).performScrollTo().assertIsSelected()
    }

    @Test fun settingsShowsVersionAndPrivacyDetails() {
        ui.onNodeWithContentDescription(label(R.string.settings)).performClick()
        text(R.string.settings_release_history).performScrollTo().assertIsDisplayed()
        text(R.string.settings_check_update).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(ui.activity.getString(R.string.settings_app_version, org.cowpedia.app.BuildConfig.VERSION_NAME))
            .performScrollTo().assertIsDisplayed()
        text(R.string.settings_data_privacy).performScrollTo().performClick()
        val dialog = hasAnyAncestor(isDialog())
        ui.onNode(hasText(label(R.string.localdesc)) and dialog).assertExists()
        ui.onNode(hasText(label(R.string.settings_gemini_explanation)) and dialog).assertExists()
        ui.onNode(hasText(label(R.string.close)) and dialog).performClick()
        ui.onNode(isDialog()).assertDoesNotExist()
    }
}
