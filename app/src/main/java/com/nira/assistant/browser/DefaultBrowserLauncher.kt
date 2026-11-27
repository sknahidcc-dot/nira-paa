package com.nira.assistant.browser

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Opens URLs and web searches strictly using the user's default Android browser,
 * never hardcoding Chrome or any specific third-party browser package.
 */
object DefaultBrowserLauncher {

    fun openUrl(context: Context, url: String): Boolean {
        return try {
            val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) {
                url
            } else {
                "https://$url"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun searchInDefaultBrowser(context: Context, query: String): String? {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        val searchUrl = "https://www.google.com/search?q=$encoded"
        return if (openUrl(context, searchUrl)) searchUrl else null
    }
}
