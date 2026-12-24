package com.dirtymangotini.secondbrain

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dirtymangotini.secondbrain.capture.CaptureEntry
import com.dirtymangotini.secondbrain.capture.CaptureTileService
import com.dirtymangotini.secondbrain.capture.CaptureWidgetProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P2 entry points: a share intent from another app lands in the Inbox, the widget and
 * tile are declared, and the quick capture action opens Inbox with the field focused.
 */
@RunWith(AndroidJUnit4::class)
class P2EntryTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun waitForTag(tag: String, timeout: Long = 15_000) {
        compose.waitUntil(timeout) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun sharedTextLandsInTheInboxWithNoFetch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "https://example.com/shared-page\nShared from Chrome test")
        }
        ActivityScenario.launch<MainActivity>(intent).use {
            waitForTag("quick_capture")
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("Shared from Chrome test", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText("1 note").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("quick_capture").assertIsDisplayed()
        }
    }

    @Test
    fun widgetAndTileAreRegisteredAndQuickCaptureFocusesTheField() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val widgetReceivers = pm.queryBroadcastReceivers(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(context.packageName),
            PackageManager.MATCH_ALL
        )
        assertTrue(widgetReceivers.any { it.activityInfo?.name == CaptureWidgetProvider::class.java.name })
        val receiverInfo = pm.getReceiverInfo(
            ComponentName(context, CaptureWidgetProvider::class.java),
            PackageManager.GET_META_DATA
        )
        assertTrue(receiverInfo.metaData?.containsKey(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER) == true)

        val tileServices = pm.queryIntentServices(
            Intent("android.service.quicksettings.action.QS_TILE").setPackage(context.packageName),
            PackageManager.MATCH_ALL
        )
        assertTrue(tileServices.any { it.serviceInfo?.name == CaptureTileService::class.java.name })

        val quick = Intent(context, MainActivity::class.java).setAction(CaptureEntry.ACTION_QUICK_CAPTURE)
        ActivityScenario.launch<MainActivity>(quick).use {
            waitForTag("quick_capture")
            compose.waitUntil(15_000) {
                runCatching {
                    compose.onNodeWithTag("quick_capture").assertIsFocused()
                    true
                }.getOrDefault(false)
            }
            compose.onNodeWithTag("quick_capture").assertIsFocused()
        }
    }
}
