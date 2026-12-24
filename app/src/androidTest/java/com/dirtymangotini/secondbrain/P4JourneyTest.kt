package com.dirtymangotini.secondbrain

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P4 emulator journeys. Everything here runs on the phone with no network and no API key:
 * meaning search with the bundled embedding model, the Review screen, the optional
 * on-device model for brain dump and notes questions, and the bundled What's new screen.
 * No test calls a real provider or uses a real key.
 */
@RunWith(AndroidJUnit4::class)
class P4JourneyTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitForTag(tag: String, timeout: Long = 20_000) {
        rule.waitUntil(timeout) {
            rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String, substring: Boolean = false, timeout: Long = 20_000) {
        rule.waitUntil(timeout) {
            rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun hideKeyboard() {
        runCatching { Espresso.closeSoftKeyboard() }
        rule.waitForIdle()
    }

    private fun capture(text: String) {
        waitForTag("quick_capture")
        rule.onNodeWithTag("quick_capture").performTextInput(text)
        rule.onNodeWithTag("save_quick").performClick()
        rule.waitUntil(15_000) {
            rule.onAllNodesWithTag("note_card").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun meaningSearchShowsModeFindsByMeaningAndKeywordStillWorks() {
        capture("Buy seeds for the vegetable patch and rake the beds")

        rule.onNodeWithTag("tab_search").performClick()
        waitForTag("search_input")
        rule.onNodeWithText("Search mode: Keyword", substring = true).assertIsDisplayed()

        // Keyword mode is unchanged: it finds words, not meaning.
        rule.onNodeWithTag("search_input").performTextInput("gardening")
        waitForText("No matches")
        hideKeyboard()

        // Meaning mode finds the garden note though "gardening" is not in it.
        rule.onNodeWithTag("search_list").performScrollToNode(hasTestTag("search_mode_meaning"))
        rule.onNodeWithTag("search_mode_meaning").performClick()
        waitForText("Search mode: Meaning", substring = true)
        waitForTag("meaning_index_status")
        rule.onNodeWithTag("meaning_index_status").assertTextContains("Meaning index", substring = true)
        waitForTag("search_result")
        waitForText("Buy seeds for the vegetable patch and rake the beds")
        waitForText("Meaning match", substring = true)

        // Keyword mode still works for an exact word from the note.
        rule.onNodeWithTag("search_list").performScrollToNode(hasTestTag("search_mode_keyword"))
        rule.onNodeWithTag("search_mode_keyword").performClick()
        waitForText("Search mode: Keyword", substring = true)
        rule.onNodeWithTag("search_input").performTextReplacement("seeds")
        waitForTag("search_result")
        waitForText("Buy seeds for the vegetable patch and rake the beds")
    }

    @Test
    fun reviewScreenShowsBacklogAndClearsTasksAndInboxItems() {
        capture("Task note\n- [ ] Call Sam today @due(2020-01-01)\n- [ ] Undated loop task")

        rule.onNodeWithTag("inbox_list").performScrollToNode(hasTestTag("open_review"))
        rule.onNodeWithTag("open_review").performClick()
        waitForTag("review_screen")
        waitForText("Call Sam today")
        waitForText("Undated loop task")
        waitForTag("review_due_task")
        waitForTag("review_loop_task")
        waitForTag("review_inbox_note")
        rule.onNodeWithTag("review_summary").assertTextContains("Tasks now due: 1", substring = true)
        rule.onNodeWithTag("review_summary").assertTextContains("Open loops: 1", substring = true)
        rule.onNodeWithTag("review_summary").assertTextContains("Stale notes: 0", substring = true)
        rule.onNodeWithTag("review_summary").assertTextContains("In Inbox: 1", substring = true)

        // Tick the task that is due now.
        rule.onNodeWithTag("review_screen").performScrollToNode(hasTestTag("review_due_check"))
        rule.onNodeWithTag("review_due_check").performClick()
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText("Tasks now due: 0", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText("Call Sam today").fetchSemanticsNodes().isEmpty()
        }

        // File the Inbox note from the same screen.
        rule.onNodeWithTag("review_screen").performScrollToNode(hasTestTag("review_inbox_file"))
        rule.onNodeWithTag("review_inbox_file").performClick()
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText("In Inbox: 0", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("review_screen").performScrollToNode(hasTestTag("review_back"))
        rule.onNodeWithTag("review_back").performClick()
        waitForTag("quick_capture")
        waitForText("Nothing waiting")
    }

    @Test
    fun onDeviceModelSplitsBrainDumpAndAnswersNotesWithSourcesOffline() {
        capture("Garden plans for spring onions")

        // Pick the optional on-device model. It needs no key and no network.
        rule.onNodeWithTag("tab_settings").performClick()
        waitForTag("open_ai_settings")
        rule.onNodeWithTag("open_ai_settings").performScrollTo().performClick()
        waitForTag("ai_engine_on_device")
        rule.onNodeWithTag("ai_engine_on_device").performScrollTo().performClick()
        waitForTag("on_device_status")
        waitForText("The on-device model is ready on this phone", substring = true)

        // Test on-device model is purely local and gives a plain success message.
        rule.onNodeWithTag("test_connection").performScrollTo().performClick()
        waitForText("On-device model works on this phone", substring = true)
        rule.onNodeWithTag("save_ai_settings").performScrollTo().performClick()
        waitForText("The on-device model is on", substring = true)
        rule.onNodeWithTag("ai_settings_back").performScrollTo().performClick()
        waitForTag("open_brain_dump")
        waitForText("AI is on with the on-device model", substring = true)

        // Brain dump on the on-device model still goes through the confirm screen.
        rule.onNodeWithTag("open_brain_dump").performScrollTo().performClick()
        waitForTag("brain_dump_input")
        waitForText("Split with AI runs on this phone", substring = true)
        rule.onNodeWithTag("brain_dump_input").performScrollTo().performTextReplacement(
            "Garden ideas\nBuy seeds #garden\n\nTools\nNeed a rake #shed"
        )
        hideKeyboard()
        rule.onNodeWithTag("split_with_ai").performScrollTo().performClick()
        waitForTag("save_proposals")
        waitForTag("proposal_title_0")
        rule.onNodeWithTag("save_proposals").performClick()
        waitForTag("quick_capture")
        waitForText("Garden ideas")
        waitForText("Tools")

        // Let the short "Saved …" snackbar clear so it cannot cover the AI hub button.
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Saved ", substring = true).fetchSemanticsNodes().isEmpty()
        }

        // Ask your notes on the on-device model: a quoted answer with a real tappable source.
        rule.onNodeWithTag("tab_ai").performClick()
        waitForTag("open_ask_notes")
        rule.onNodeWithTag("open_ask_notes").performScrollTo().performClick()
        waitForTag("retrieval_question")
        waitForTag("chat_provider")
        rule.onNodeWithTag("chat_provider").assertTextContains("on-device model", substring = true)
        rule.onNodeWithTag("retrieval_question").performScrollTo()
            .performTextReplacement("Where do onions go?")
        hideKeyboard()
        rule.onNodeWithTag("ask_notes").performScrollTo().performClick()
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText("Asking…").fetchSemanticsNodes().isEmpty()
        }
        rule.onNodeWithTag("ai_chat_screen").performScrollToNode(hasTestTag("source_1"))
        waitForTag("source_1")
        waitForText("Sources used")
        rule.onNodeWithTag("source_1").performScrollTo().assertIsDisplayed().performClick()
        waitForTag("note_title")
        waitForText("Garden plans for spring onions", substring = true)
    }

    @Test
    fun whatsNewShowsBundledChangelogNewestFirstAndMarksCurrentVersion() {
        waitForTag("quick_capture")
        rule.onNodeWithTag("tab_settings").performClick()
        waitForTag("open_changelog")
        rule.onNodeWithTag("open_changelog").performScrollTo().performClick()
        waitForTag("changelog_screen")

        waitForTag("changelog_version_0.4.0")
        waitForText("Version 0.4.0")
        waitForTag("changelog_current")
        waitForText("This version")

        // Scroll through the newer entries and down to the oldest one, v0.1.0.
        rule.onNodeWithTag("changelog_version_0.3.0").performScrollTo().assertIsDisplayed()
        waitForText("Version 0.3.0")
        rule.onNodeWithTag("changelog_version_0.1.0").performScrollTo().assertIsDisplayed()
        waitForText("Version 0.1.0")
        rule.onNodeWithTag("changelog_back").performScrollTo().performClick()
        waitForTag("settings_screen")
    }
}
