package com.dirtymangotini.secondbrain.capture

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.dirtymangotini.secondbrain.R

/** Home screen widget: one tap opens Second Brain with the quick capture box ready. */
class CaptureWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_capture)
        views.setOnClickPendingIntent(
            R.id.widget_capture_root,
            CaptureEntry.quickCapturePendingIntent(context)
        )
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
