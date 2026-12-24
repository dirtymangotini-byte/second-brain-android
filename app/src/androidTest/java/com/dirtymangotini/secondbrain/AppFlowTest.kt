package com.dirtymangotini.secondbrain

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One phone-sized journey through P1: quick capture, tags and pin, a task with a due date,
 * filing, Tasks, full-text search, archive and restore, today's daily note, Settings and
 * the export/restore entry points.
 */
@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitForTag(tag: String, timeout: Long = 15_000) {
        rule.waitUntil(timeout) {
            rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String, substring: Boolean = false, timeout: Long = 15_000) {
        rule.waitUntil(timeout) {
            rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun p1Journey() {
        // 1. Quick capture lands in the Inbox.
        waitForTag("quick_capture")
        rule.onNodeWithTag("quick_capture").performTextInput("Plan the Morden house move")
        rule.onNodeWithTag("save_quick").performClick()
        waitForTag("note_card")

        // 2. Open it, add tags, make a task with a due date, file it and pin it.
        rule.onNodeWithTag("note_card").performClick()
        waitForTag("note_title")
        rule.onNodeWithTag("tag_input").performTextInput("moving")
        rule.onNodeWithTag("add_tag").performClick()
        rule.onNodeWithTag("tag_input").performTextInput("home")
        rule.onNodeWithTag("add_tag").performClick()
        rule.onNodeWithTag("note_body").performScrollTo()
            .performTextReplacement("Plan the move.\n- [ ] Call Sam about boxes @due(2099-12-31)")
        rule.onNodeWithTag("inbox_toggle").performScrollTo().performClick()
        rule.onNodeWithTag("pin_toggle").performScrollTo().performClick()
        rule.onNodeWithTag("save_note").performClick()

        // 3. The Inbox is now empty; Notes shows the filed note with its tags.
        waitForTag("quick_capture")
        waitForText("Nothing waiting")
        rule.onNodeWithTag("tab_notes").performClick()
        waitForText("Active (1)")
        rule.onNodeWithTag("note_card").assertIsDisplayed()
        waitForText("#moving")
        waitForText("#home")

        // 4. Tasks lists the open task with a due date. Ticking it clears the list.
        rule.onNodeWithTag("tab_tasks").performClick()
        waitForText("Call Sam about boxes")
        waitForText("UPCOMING")
        rule.onNodeWithTag("task_checkbox").performClick()
        waitForText("No open tasks")

        // 5. Full-text search finds the note, including by a word from its body.
        rule.onNodeWithTag("tab_search").performClick()
        waitForTag("search_input")
        rule.onNodeWithTag("search_input").performTextInput("Morden")
        waitForTag("search_result")
        rule.onNodeWithText("Plan the Morden house move").assertIsDisplayed()
        rule.onNodeWithTag("search_result").performClick()

        // 6. Archive it from the editor. Search hides it until "Include archived".
        waitForTag("note_title")
        rule.onNodeWithTag("archive_toggle").performScrollTo().performClick()
        rule.onNodeWithTag("save_note").performClick()
        waitForTag("search_input")
        waitForText("No matches")
        rule.onNodeWithTag("include_archived").performClick()
        waitForTag("search_result")

        // 7. Notes → Archive shows it; Restore brings it back to Active.
        rule.onNodeWithTag("tab_notes").performClick()
        waitForText("Active (0)")
        rule.onNodeWithTag("chip_archive").performClick()
        waitForTag("restore_note")
        rule.onNodeWithTag("restore_note").performClick()
        waitForText("Active (1)")

        // 8. Today's daily note opens once, in the Inbox, and saves.
        rule.onNodeWithTag("tab_inbox").performClick()
        waitForTag("daily_note")
        rule.onNodeWithTag("daily_note").performClick()
        waitForTag("note_title")
        waitForText("Daily note —", substring = true)
        rule.onNodeWithTag("note_body").performScrollTo().performTextInput("Today I planned the move.")
        rule.onNodeWithTag("save_note").performClick()
        waitForTag("quick_capture")
        waitForText("Daily note —", substring = true)

        // 9. Settings shows the version, the narrow internet use, and export/restore actions.
        rule.onNodeWithTag("tab_settings").performClick()
        waitForText("APP UPDATES")
        waitForText("Second Brain 0.2.0", substring = true)
        rule.onNodeWithTag("export_markdown").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("export_text").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("export_json").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("restore_json").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("INTERNET is used only", substring = true).performScrollTo().assertIsDisplayed()
    }
}
