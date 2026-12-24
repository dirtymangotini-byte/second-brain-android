package com.dirtymangotini.secondbrain

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One phone-sized P2 journey: wiki link autocomplete, unresolved link create, backlinks,
 * and a link that still opens its target after the target is renamed. The voice disclosure
 * is checked on the editor, and the links path also proves edits are saved before opening.
 */
@RunWith(AndroidJUnit4::class)
class P2FlowTest {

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

    private fun waitForTitle(text: String, timeout: Long = 15_000) {
        rule.waitUntil(timeout) {
            runCatching {
                rule.onNodeWithTag("note_title").assertTextContains(text)
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun p2LinksAutocompleteCreateBacklinksAndRename() {
        // 1. Make a target note first, so autocomplete has something to offer.
        waitForTag("quick_capture")
        rule.onNodeWithTag("quick_capture").performTextInput("Alpha target note")
        rule.onNodeWithTag("save_quick").performClick()
        waitForTag("note_card")

        // 2. Capture the source note. It becomes the newest card in the Inbox.
        rule.onNodeWithTag("quick_capture").performTextInput("Link source note")
        rule.onNodeWithTag("save_quick").performClick()
        rule.waitUntil(15_000) {
            rule.onAllNodesWithTag("note_card").fetchSemanticsNodes().size == 2
        }
        rule.onAllNodesWithTag("note_card")[0].performClick()
        waitForTitle("Link source note")

        // 3. Typing an open [[ shows autocomplete. Tapping a suggestion completes the link.
        rule.onNodeWithTag("note_body").performScrollTo().performTextClearance()
        rule.onNodeWithTag("note_body").performTextInput("See [[Al")
        waitForTag("wiki_suggestion")
        // The suggestion card sits below the multi-line Note field, so scroll to it first.
        rule.onNodeWithTag("wiki_suggestion").performScrollTo().performClick()
        rule.waitUntil(15_000) {
            runCatching {
                rule.onNodeWithTag("note_body").assertTextContains("See [[Alpha target note]]")
                true
            }.getOrDefault(false)
        }

        // 4. Add an unresolved link. The on-screen voice disclosure is plain and present.
        rule.onNodeWithTag("note_body").performScrollTo()
            .performTextReplacement("See [[Alpha target note]]\nAnd [[Beta target note]]")
        rule.onNodeWithTag("voice_disclosure").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("No cloud speech is used", substring = true).assertIsDisplayed()
        rule.onNodeWithTag("save_note").performClick()
        waitForTag("quick_capture")
        waitForText("Link source note")

        // 5. Reopen the source: Alpha opens, Beta offers Create note.
        rule.onAllNodesWithTag("note_card")[0].performClick()
        waitForTitle("Link source note")
        rule.onNodeWithTag("links_panel").performScrollTo()
        waitForTag("open_link_Alpha target note")
        waitForTag("create_link_Beta target note")
        rule.onNodeWithTag("open_link_Alpha target note").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("create_link_Beta target note").performScrollTo().performClick()

        // 6. Create note opens the new target, and its backlinks panel shows the source.
        waitForTitle("Beta target note")
        rule.onNodeWithTag("backlinks_panel").performScrollTo()
        waitForTag("backlink_item")
        waitForText("Link source note")
        rule.onNodeWithTag("backlink_item").performScrollTo().assertIsDisplayed()

        // 7. Rename the target, then reopen the source from the Inbox.
        rule.onNodeWithTag("note_title").performScrollTo().performTextReplacement("Beta renamed")
        rule.onNodeWithTag("save_note").performClick()
        waitForTag("quick_capture")
        waitForText("Beta renamed")
        waitForText("Link source note")
        rule.onNodeWithTag("inbox_list").performScrollToNode(hasText("Link source note"))
        rule.onNodeWithText("Link source note").performClick()
        waitForTitle("Link source note")

        // 8. The old [[Beta target note]] label now shows the current title, and opens it by ID.
        rule.onNodeWithTag("open_link_Beta target note").performScrollTo()
        waitForText("Links to: Beta renamed")
        rule.onNodeWithTag("open_link_Beta target note").performClick()
        waitForTitle("Beta renamed")

        // 9. The target's backlink still leads back to the source note.
        rule.onNodeWithTag("backlinks_panel").performScrollTo()
        waitForTag("backlink_item")
        rule.onNodeWithTag("backlink_item").performScrollTo().performClick()
        waitForTitle("Link source note")
    }
}
