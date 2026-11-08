package com.kammerath.LolwutPlayer

import java.net.URI

sealed interface M3uPlaylist {
    /** The file is an HLS media/master playlist and should be handed to the HLS source as-is. */
    data object Hls : M3uPlaylist

    /** The file is a simple (extended) M3U list of stream URLs. */
    data class Entries(val urls: List<String>) : M3uPlaylist

    companion object {
        fun parse(content: String, baseUrl: String): M3uPlaylist {
            val lines = content.removePrefix("\uFEFF").lines().map { it.trim() }
            if (lines.any { it.startsWith("#EXT-X-") }) return Hls
            val urls = lines
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { resolve(baseUrl, it) }
            return Entries(urls)
        }

        private fun resolve(baseUrl: String, entry: String): String? = runCatching {
            val uri = URI(entry.replace(" ", "%20"))
            if (uri.isAbsolute) uri.toString() else URI(baseUrl).resolve(uri).toString()
        }.getOrNull()
    }
}
