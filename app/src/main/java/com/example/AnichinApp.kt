package com.example

import android.app.Application
import com.example.notifications.EpisodeNotificationHelper
import java.io.File

class AnichinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        EpisodeNotificationHelper.ensureChannel(this)
        // Pastikan direktori cache WebView tersedia agar Simple Cache Backend tidak gagal saat startup.
        runCatching {
            File(cacheDir, "WebView/Default/HTTP Cache/Code Cache/js").mkdirs()
        }
    }
}
