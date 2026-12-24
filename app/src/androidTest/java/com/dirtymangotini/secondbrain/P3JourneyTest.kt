package com.dirtymangotini.secondbrain

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P3 emulator journeys. No test calls a real provider. The settings test saves a fake key
 * to the real Android Keystore but never taps Test connection. The brain dump and
 * retrieval tests use the no-key paths so no network call can happen.
 */
@RunWith(AndroidJUnit4::class)
class P3JourneyTest {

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

    private fun hideKeyboard() {
        runCatching { Espresso.closeSoftKeyboard() }
        rule.waitForIdle()
    }

    @Test
    fun settingsScreensSaveProviderAndKeepKeyEncrypted() {
        waitForTag("quick_capture")

        // Settings tab has the AI section and opens the provider settings screen.
        rule.onNodeWithTag("tab_settings").performClick()
        waitForTag("open_ai_settings")
        waitForText("AI (YOUR OWN KEY)")
        rule.onNodeWithTag("open_ai_settings").performScrollTo().performClick()
        waitForTag("ai_base_url")
        waitForTag("ai_key_state")
        rule.onNodeWithTag("ai_key_state").assertTextContains("No key is saved.", substring = true)

        // All three provider families are offered.
        rule.onNodeWithTag("ai_provider_openai_compatible").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("ai_provider_anthropic").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("ai_provider_gemini").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("ai_provider_anthropic").performScrollTo().performClick()

        rule.onNodeWithTag("ai_base_url").performScrollTo().performTextReplacement("https://api.anthropic.com")
        rule.onNodeWithTag("ai_model").performScrollTo().performTextReplacement("claude-test-model")
        rule.onNodeWithTag("ai_api_key").performScrollTo().performTextReplacement("sk-ant-test-not-a-real-key")
        hideKeyboard()

        // Save stores the provider and encrypts the key in the real Android Keystore.
        rule.onNodeWithTag("save_ai_settings").performScrollTo().performClick()
        waitForTag("ai_settings_message")
        waitForText("encrypted with Android Keystore", substring = true)
        waitForText("A key is saved safely on this phone.", substring = true)
        rule.onNodeWithTag("remove_ai_key").performScrollTo().assertIsDisplayed()

        // Test connection is present but CI never taps it: that would call a real provider.
        rule.onNodeWithTag("test_connection").performScrollTo().assertIsDisplayed()

        // Back goes to the AI hub, which now shows the saved provider and model.
        rule.onNodeWithTag("ai_settings_back").performScrollTo().performClick()
        waitForTag("open_brain_dump")
        waitForText("Anthropic Claude", substring = true)
        waitForText("claude-test-model", substring = true)
    }

    @Test
    fun brainDumpWithoutKeyShowsNoKeyPathAndConfirmEditsDropsAndSaves() {
        waitForTag("quick_capture")
        rule.onNodeWithTag("tab_ai").performClick()
        waitForTag("open_brain_dump")
        rule.onNodeWithTag("open_brain_dump").performScrollTo().performClick()
        waitForTag("brain_dump_input")
        waitForTag("brain_dump_no_key")
        waitForText("No AI key is set", substring = true)
        rule.onNodeWithTag("save_as_one_note").performScrollTo().assertIsDisplayed()

        // No key: split on the phone into proposals. Nothing is saved yet.
        rule.onNodeWithTag("brain_dump_input").performScrollTo().performTextReplacement(
            "Garden plans\nBuy seeds for the beds #garden\n\nTools\nNeed a new rake #shed"
        )
        hideKeyboard()
        rule.onNodeWithTag("split_locally").performScrollTo().performClick()
        waitForTag("save_proposals")
        waitForTag("proposal_title_0")
        waitForText("Nothing is saved yet", substring = true)

        // Edit the first proposal title, drop the second proposal, keep the first.
        rule.onNodeWithTag("proposal_title_0").performScrollTo().performTextReplacement("Garden plans 2027")
        hideKeyboard()
        rule.onNodeWithTag("proposal_keep_1").performScrollTo().performClick()
        waitForText("1 note will be saved to the Inbox.")
        rule.onNodeWithTag("save_proposals").performClick()

        // Saved kept proposals land in the Inbox. The dropped proposal is not there.
        waitForTag("quick_capture")
        waitForText("Garden plans 2027")
        waitForText("#garden")
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText("Tools").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun brainDumpWithoutKeyCanSavePlainNote() {
        waitForTag("quick_capture")
        rule.onNodeWithTag("tab_ai").performClick()
        waitForTag("open_brain_dump")
        rule.onNodeWithTag("open_brain_dump").performScrollTo().performClick()
        waitForTag("brain_dump_input")
        waitForTag("brain_dump_no_key")

        rule.onNodeWithTag("brain_dump_input").performScrollTo()
            .performTextReplacement("Plain thought for later")
        hideKeyboard()
        rule.onNodeWithTag("save_as_one_note").performScrollTo().performClick()

        waitForTag("quick_capture")
        waitForText("Plain thought for later")
    }

    @Test
    fun retrievalWithoutKeyShowsNoKeyNoticePreviewsContextAndCannotAsk() {
        waitForTag("quick_capture")
        rule.onNodeWithTag("quick_capture").performTextInput("Garden plans for spring onions")
        rule.onNodeWithTag("save_quick").performClick()
        waitForTag("note_card")

        // No key: the ask button is off, but the local context pack can be previewed.
        rule.onNodeWithTag("tab_ai").performClick()
        waitForTag("open_ask_notes")
        rule.onNodeWithTag("open_ask_notes").performScrollTo().performClick()
        waitForTag("retrieval_question")
        waitForTag("chat_no_key")
        waitForText("No AI key is set", substring = true)
        rule.onNodeWithTag("ask_notes").performScrollTo().assertIsNotEnabled()

        rule.onNodeWithTag("retrieval_question").performScrollTo()
            .performTextReplacement("garden onions")
        rule.onNodeWithTag("retrieval_question").performImeAction()
        hideKeyboard()
        rule.onNodeWithTag("preview_context").performScrollTo().performClick()
        waitForTag("context_preview_dialog")
        waitForText("Garden plans for spring onions", substring = true)
        waitForText("NOT_COVERED", substring = true)
        rule.onNodeWithTag("close_preview").performClick()
        waitForTag("retrieval_question")
    }
}
