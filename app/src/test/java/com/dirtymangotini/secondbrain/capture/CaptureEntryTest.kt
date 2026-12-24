package com.dirtymangotini.secondbrain.capture

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.dirtymangotini.secondbrain.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CaptureEntryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun quickCaptureIntentOpensMainActivityWithTheSharedAction() {
        val intent = CaptureEntry.quickCaptureIntent(context)
        assertEquals(CaptureEntry.ACTION_QUICK_CAPTURE, intent.action)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
        assertTrue(CaptureEntry.isQuickCapture(intent))
    }

    @Test
    fun unrelatedIntentIsNotQuickCapture() {
        assertFalse(CaptureEntry.isQuickCapture(null))
        assertFalse(CaptureEntry.isQuickCapture(Intent(Intent.ACTION_SEND)))
        assertFalse(CaptureEntry.isQuickCapture(Intent(Intent.ACTION_MAIN)))
    }

    @Test
    fun pendingIntentKeepsTheSameQuickCaptureAction() {
        val pending = CaptureEntry.quickCapturePendingIntent(context)
        val shadow = shadowOf(pending)
        assertEquals(PendingIntent.FLAG_IMMUTABLE, shadow.flags and PendingIntent.FLAG_IMMUTABLE)
        val saved = shadow.savedIntent
        assertEquals(CaptureEntry.ACTION_QUICK_CAPTURE, saved.action)
        assertEquals(MainActivity::class.java.name, saved.component?.className)
    }
}
