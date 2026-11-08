package com.kammerath.LolwutPlayer

import android.content.Context

/** Most-recently-played URLs, newest first, without duplicates. */
object UrlHistory {
    const val MAX_ENTRIES = 8

    fun push(history: List<String>, url: String, max: Int = MAX_ENTRIES): List<String> =
        (listOf(url) + history.filterNot { it == url }).take(max)

    // URLs never contain raw newlines, so they are a safe separator.
    fun encode(history: List<String>): String = history.joinToString("\n")

    fun decode(raw: String?): List<String> =
        raw.orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_ENTRIES)
}

class UrlHistoryStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("url_history", Context.MODE_PRIVATE)

    fun load(): List<String> = UrlHistory.decode(prefs.getString(KEY, null))

    fun add(url: String): List<String> {
        val updated = UrlHistory.push(load(), url)
        prefs.edit().putString(KEY, UrlHistory.encode(updated)).apply()
        return updated
    }

    private companion object {
        const val KEY = "urls"
    }
}
