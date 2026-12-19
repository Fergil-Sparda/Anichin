package com.example.notifications

import android.util.Xml
import com.example.data.local.EpisodeUpdateEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

object EpisodeFeedFetcher {

    private const val RSS_URL = "https://anichin.moe/feed/"
    private const val HOME_URL = "https://anichin.moe/"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun fetchLatestEpisodes(): Result<List<EpisodeUpdateEntity>> = withContext(Dispatchers.IO) {
        val rssResult = fetchFromRss()
        if (rssResult.isSuccess && rssResult.getOrNull()?.isNotEmpty() == true) {
            return@withContext rssResult
        }

        val htmlResult = fetchFromHomeHtml()
        if (htmlResult.isSuccess && htmlResult.getOrNull()?.isNotEmpty() == true) {
            return@withContext htmlResult
        }

        val error = rssResult.exceptionOrNull() ?: htmlResult.exceptionOrNull()
            ?: IllegalStateException("Tidak dapat memuat daftar episode terbaru dari anichin.moe.")
        Result.failure(error)
    }

    private fun fetchFromRss(): Result<List<EpisodeUpdateEntity>> = runCatching {
        val request = Request.Builder()
            .url(RSS_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} saat membaca feed RSS")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank() || !body.contains("<item", ignoreCase = true)) {
                error("Feed RSS kosong atau tidak didukung")
            }
            parseRss(body)
        }
    }

    private fun parseRss(xml: String): List<EpisodeUpdateEntity> {
        val results = mutableListOf<EpisodeUpdateEntity>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""
        var now = System.currentTimeMillis()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "item" -> {
                            insideItem = true
                            title = ""
                            link = ""
                            description = ""
                            pubDate = ""
                        }
                        "title" -> if (insideItem) title = parser.nextText().trim()
                        "link" -> if (insideItem) link = parser.nextText().trim()
                        "description" -> if (insideItem) description = cleanHtml(parser.nextText())
                        "pubdate" -> if (insideItem) pubDate = parser.nextText().trim()
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                        insideItem = false
                        if (link.startsWith("http") && title.isNotBlank()) {
                            results.add(
                                EpisodeUpdateEntity(
                                    url = link,
                                    title = cleanHtml(title),
                                    subtitle = description.take(120).ifBlank { "Episode terbaru tersedia di anichin.moe" },
                                    pubDate = simplifyPubDate(pubDate),
                                    detectedAt = now--
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return results.take(20)
    }

    private fun fetchFromHomeHtml(): Result<List<EpisodeUpdateEntity>> = runCatching {
        val request = Request.Builder()
            .url(HOME_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} saat membaca halaman utama")
            }
            val html = response.body?.string().orEmpty()
            val episodeRegex = Regex(
                """<a[^>]+href="(https?://(?:www\.)?anichin\.moe/[^"]*episode[^"]*)"[^>]*title="([^"]+)"[^>]*>""",
                setOf(RegexOption.IGNORE_CASE)
            )
            val altRegex = Regex(
                """<a[^>]+href="(https?://(?:www\.)?anichin\.moe/[^"]+)"[^>]*class="[^"]*tip[^"]*"[^>]*title="([^"]+)"[^>]*>""",
                setOf(RegexOption.IGNORE_CASE)
            )
            val seen = mutableSetOf<String>()
            val items = mutableListOf<EpisodeUpdateEntity>()
            var timestamp = System.currentTimeMillis()

            (episodeRegex.findAll(html) + altRegex.findAll(html)).forEach { match ->
                val url = match.groupValues[1].trim()
                val rawTitle = cleanHtml(match.groupValues[2])
                if (url.isNotBlank() && rawTitle.length > 3 && seen.add(url)) {
                    items.add(
                        EpisodeUpdateEntity(
                            url = url,
                            title = rawTitle,
                            subtitle = "Update terbaru dari anichin.moe",
                            pubDate = "Terbaru",
                            detectedAt = timestamp--
                        )
                    )
                }
            }
            if (items.isEmpty()) error("Tidak ada item episode yang ditemukan pada halaman")
            items.take(20)
        }
    }

    private fun cleanHtml(input: String): String {
        return input
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#8211;", "–")
            .replace("&#8217;", "’")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun simplifyPubDate(raw: String): String {
        if (raw.isBlank()) return "Terbaru"
        // e.g. "Fri, 18 Dec 2026 10:30:00 +0000" -> "18 Dec · 10:30"
        val parts = raw.split(" ")
        return if (parts.size >= 5) {
            val day = parts[1]
            val month = parts[2]
            val time = parts[4].take(5)
            "$day $month · $time"
        } else {
            raw.take(20)
        }
    }
}
