package com.example

import android.app.Application
import com.example.notifications.EpisodeNotificationHelper

class AnichinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        EpisodeNotificationHelper.ensureChannel(this)
    }
}
