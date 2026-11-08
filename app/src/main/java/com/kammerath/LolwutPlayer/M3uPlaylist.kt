package com.kammerath.LolwutPlayer

import java.net.URI

data class M3uChannel(val name: String, val url: String)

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

        /** Parses an extended M3U list into named channels; unnamed entries use their URL as name. */
        fun parseChannels(content: String, baseUrl: String = ""): List<M3uChannel> {
            val channels = mutableListOf<M3uChannel>()
            var pendingName: String? = null
            for (line in content.removePrefix("\uFEFF").lines().map { it.trim() }) {
                when {
                    line.startsWith("#EXTINF", ignoreCase = true) -> pendingName = extInfName(line)
                    line.isEmpty() || line.startsWith("#") -> Unit
                    else -> {
                        resolve(baseUrl, line)?.let { url ->
                            channels += M3uChannel(pendingName?.takeIf { it.isNotEmpty() } ?: url, url)
                        }
                        pendingName = null
                    }
                }
            }
            return channels
        }

        // The title follows the first comma after any quoted attributes, e.g. `#EXTINF:-1 tvg-id="a,b",Name`.
        private fun extInfName(line: String): String {
            val attributesEnd = line.lastIndexOf('"').coerceAtLeast(0)
            return line.substring(attributesEnd).substringAfter(',', "").trim()
        }

        private fun resolve(baseUrl: String, entry: String): String? = runCatching {
            val uri = URI(entry.replace(" ", "%20"))
            if (uri.isAbsolute) uri.toString() else URI(baseUrl).resolve(uri).toString()
        }.getOrNull()
    }
}
