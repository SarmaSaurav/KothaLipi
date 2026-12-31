package com.axomiya.tinyasr.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.axomiya.tinyasr.KothaLipiApp
import com.axomiya.tinyasr.MainActivity
import com.axomiya.tinyasr.R
import com.axomiya.tinyasr.i18n.stringsFor

/**
 * Compact home-screen widget showing the latest saved Assamese transcript snippet
 * with a one-tap mic button that launches straight into listening mode.
 */
class DictationWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DictationWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
        ) {
            val app = context.applicationContext as KothaLipiApp
            val strings = stringsFor(app.currentUiLanguage())
            val latest = app.transcriptStore.records.value.firstOrNull()?.text
                ?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()

            val views = RemoteViews(context.packageName, R.layout.widget_dictation)
            views.setTextViewText(R.id.widget_title, strings.appTitle)
            views.setTextViewText(R.id.widget_preview, latest ?: strings.tapToSpeakTitle)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                100 + widgetId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)

            val micIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_MIC, true)
            }
            val micPi = PendingIntent.getActivity(
                context,
                200 + widgetId,
                micIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_mic_button, micPi)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
