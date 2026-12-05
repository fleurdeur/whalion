package com.whalion.deep

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.whalion.deep.widget.WhaleWidgetProvider

class WhalionApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.ensureChannel(this)
        ReminderScheduler.reschedule(this)
        WhaleWidgetProvider.updateAll(this)
    }
}
