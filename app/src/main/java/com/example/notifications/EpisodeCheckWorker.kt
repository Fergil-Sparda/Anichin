package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.AppPreferences
import com.example.data.local.AppDatabase
import kotlinx.coroutines.flow.first

class EpisodeCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        val settings = prefs.settingsFlow.first()
        if (!settings.notificationsEnabled) return Result.success()

        val dao = AppDatabase.getInstance(applicationContext).episodeUpdateDao()
        val existingUrls = dao.getAllUrls().toSet()

        val fetchResult = EpisodeFeedFetcher.fetchLatestEpisodes()
        val episodes = fetchResult.getOrElse {
            return Result.retry()
        }

        val newEpisodes = episodes.filter { it.url !in existingUrls }
        if (newEpisodes.isNotEmpty()) {
            // On the very first sync, mark older ones read except the top 1 so we don't flood the user.
            val isFirstSync = existingUrls.isEmpty()
            val toInsert = if (isFirstSync) {
                newEpisodes.mapIndexed { index, item -> item.copy(isRead = index > 0) }
            } else {
                newEpisodes
            }
            dao.insertAllIgnore(toInsert)

            if (!isFirstSync) {
                EpisodeNotificationHelper.showNewEpisodeNotification(
                    context = applicationContext,
                    episode = newEpisodes.first(),
                    newCount = newEpisodes.size
                )
            }
        }

        prefs.setLastCheckedTimestamp(System.currentTimeMillis())
        return Result.success()
    }
}
