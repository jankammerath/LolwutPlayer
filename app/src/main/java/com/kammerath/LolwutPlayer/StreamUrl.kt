package com.kammerath.LolwutPlayer

import java.net.URI

object StreamUrl {
    private val SUPPORTED_SCHEMES = setOf("http", "https", "rtsp", "rtmp", "file", "content")

    /** Trims input and assumes http:// when no scheme is given. Returns null if unusable. */
    fun normalize(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        val candidate = if ("://" in trimmed || trimmed.startsWith("content:") || trimmed.startsWith("file:")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme !in SUPPORTED_SCHEMES) return null
        if (scheme in setOf("http", "https", "rtsp", "rtmp") && uri.host.isNullOrEmpty()) return null
        return candidate
    }

    private fun extension(url: String): String =
        runCatching { URI(url).path }.getOrNull().orEmpty()
            .substringAfterLast('/').substringAfterLast('.', "").lowercase()

    /** A plain `.m3u` file may be a simple list of URLs or an HLS playlist, so it must be inspected. */
    fun isM3uPlaylist(url: String): Boolean = extension(url) == "m3u"

    fun isHls(url: String): Boolean = extension(url) == "m3u8"

    fun isTransportStream(url: String): Boolean = extension(url) in setOf("ts", "m2ts", "mts")
}
