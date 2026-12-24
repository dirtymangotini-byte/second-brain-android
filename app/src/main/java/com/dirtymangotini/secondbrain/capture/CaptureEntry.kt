package com.dirtymangotini.secondbrain.capture

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.dirtymangotini.secondbrain.MainActivity

/** The one intent used by the home screen widget and the Quick Settings tile. */
object CaptureEntry {

    const val ACTION_QUICK_CAPTURE = "com.dirtymangotini.secondbrain.action.QUICK_CAPTURE"
    private const val REQUEST_CODE = 4101

    fun quickCaptureIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_QUICK_CAPTURE
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

    fun quickCapturePendingIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            quickCaptureIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun isQuickCapture(intent: Intent?): Boolean = intent?.action == ACTION_QUICK_CAPTURE
}
