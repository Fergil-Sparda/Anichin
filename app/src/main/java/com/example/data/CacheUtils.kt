package com.example.data

import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object CacheUtils {

    suspend fun getCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        val cacheDir = context.cacheDir
        val webViewCacheDir = File(context.applicationInfo.dataDir, "cache/WebView")
        val appWebViewDir = File(context.applicationInfo.dataDir, "app_webview/Default/Cache")
        val codeCacheDir = context.codeCacheDir

        var total = 0L
        val counted = mutableSetOf<String>()
        listOf(cacheDir, webViewCacheDir, appWebViewDir, codeCacheDir).forEach { dir ->
            if (dir.exists()) {
                val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                if (counted.none { canonical.startsWith(it) }) {
                    counted.add(canonical)
                    total += dirSize(dir)
                }
            }
        }
        total
    }

    suspend fun clearLocalCache(context: Context, webView: WebView?) {
        withContext(Dispatchers.Main) {
            webView?.clearCache(true)
            webView?.clearFormData()
        }
        withContext(Dispatchers.IO) {
            context.cacheDir?.listFiles()?.forEach { child ->
                // Biarkan folder cache/WebView dikelola internal oleh Chromium via clearCache(true).
                if (child.name.equals("WebView", ignoreCase = true)) return@forEach
                if (child.isDirectory) {
                    child.deleteContentsRecursively()
                }
                runCatching { child.delete() }
            }
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale("id", "ID"), "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale("id", "ID"), "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale("id", "ID"), "%.2f GB", gb)
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    private fun File.deleteContentsRecursively() {
        listFiles()?.forEach { child ->
            if (child.isDirectory) {
                child.deleteContentsRecursively()
            }
            runCatching { child.delete() }
        }
    }
}
