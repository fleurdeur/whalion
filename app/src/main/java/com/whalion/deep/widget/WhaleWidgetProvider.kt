package com.whalion.deep.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.whalion.deep.MainActivity
import com.whalion.deep.R
import com.whalion.deep.data.Profile
import com.whalion.deep.data.ProfileRepository
import java.text.NumberFormat
import java.util.Locale

open class WhaleWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, build(context, false))
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val wide = ComponentName(context, WhaleWidgetProvider::class.java)
            manager.getAppWidgetIds(wide).forEach { id ->
                manager.updateAppWidget(id, build(context, false))
            }
            val small = ComponentName(context, WhaleWidgetSmall::class.java)
            manager.getAppWidgetIds(small).forEach { id ->
                manager.updateAppWidget(id, build(context, true))
            }
        }

        fun build(context: Context, small: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, if (small) R.layout.whale_widget_small else R.layout.whale_widget)
            val profile = runCatching { ProfileRepository(context).profile.value }.getOrDefault(Profile())
            val depth = NumberFormat.getIntegerInstance(Locale.US).format(profile.totalDepth)
            val streak = profile.streak
            if (small) {
                views.setTextViewText(R.id.widget_small_depth, depth + " m")
                views.setTextViewText(R.id.widget_small_streak, if (streak == 1) "1 day" else streak.toString() + " days")
            } else {
                views.setTextViewText(R.id.widget_depth, depth + " m")
                views.setTextViewText(
                    R.id.widget_line,
                    if (streak == 1) "1 day streak · keep descending"
                    else streak.toString() + " day streak · keep descending"
                )
                views.setTextViewText(R.id.widget_action, "Dive")
            }
            val intent = Intent(context, MainActivity::class.java).apply {
                action = "com.whalion.deep.DAILY"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context, if (small) 9101 else 9100, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(if (small) R.id.widget_small_depth else R.id.widget_action, pending)
            return views
        }
    }
}

class WhaleWidgetSmall : WhaleWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, build(context, true))
        }
    }
}