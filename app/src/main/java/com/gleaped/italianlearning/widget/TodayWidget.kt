package com.gleaped.italianlearning.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.util.Log
import android.widget.RemoteViews
import com.gleaped.italianlearning.ItalianoApp
import com.gleaped.italianlearning.R
import com.gleaped.italianlearning.domain.reminders.ReminderTarget
import com.gleaped.italianlearning.domain.reminders.WidgetText
import com.gleaped.italianlearning.reminders.DeepLinks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** "Italiano · Oggi" on the home screen: whether anything is waiting, and one tap to start. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                render(context, manager, ids)
            } catch (e: Exception) {
                Log.e("TodayWidget", "Widget update failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val REQUEST_START = 40
        private const val REQUEST_REVIEW = 41

        /** Redraws every placed widget, e.g. when the app goes to the background after practice. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                runCatching { render(context, manager, ids) }.onFailure { Log.e("TodayWidget", "Widget refresh failed", it) }
            }
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val container = (context.applicationContext as ItalianoApp).container
            val settings = container.settings.current()
            val ready = container.learning.reviewReadyCount(settings.dailyNewCards)
            val (headline, detail) = WidgetText.of(ready, container.learning.practicedToday(), container.settings.planHint())
            val start = PendingIntent.getActivity(
                context, REQUEST_START, DeepLinks.intentFor(context, ReminderTarget.Today),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val review = PendingIntent.getActivity(
                context, REQUEST_REVIEW, DeepLinks.intentFor(context, ReminderTarget.Review),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val views = RemoteViews(context.packageName, R.layout.widget_today).apply {
                setTextViewText(R.id.widget_headline, headline)
                setTextViewText(R.id.widget_detail, detail)
                setOnClickPendingIntent(R.id.widget_root, start)
                setOnClickPendingIntent(R.id.widget_start, start)
                setOnClickPendingIntent(R.id.widget_review, review)
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
