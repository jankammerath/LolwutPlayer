package com.kammerath.LolwutPlayer

import org.junit.Assert.assertEquals
import org.junit.Test

class M3uPlaylistTest {
    @Test
    fun `hls playlist is detected`() {
        val content = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:6\nseg0.ts\n"
        assertEquals(M3uPlaylist.Hls, M3uPlaylist.parse(content, "http://host/live.m3u"))
    }

    @Test
    fun `simple playlist entries are resolved against the playlist url`() {
        val content = "\uFEFF#EXTM3U\n#EXTINF:-1,Channel 1\nhttp://cdn/one.ts\n\n#EXTINF:-1,Channel 2\nsub/two.m3u8\n"
        assertEquals(
            M3uPlaylist.Entries(listOf("http://cdn/one.ts", "http://host/lists/sub/two.m3u8")),
            M3uPlaylist.parse(content, "http://host/lists/tv.m3u"),
        )
    }

    @Test
    fun `empty playlist yields no entries`() {
        assertEquals(M3uPlaylist.Entries(emptyList()), M3uPlaylist.parse("#EXTM3U\n", "http://h/a.m3u"))
    }

    @Test
    fun `channels take their name from the preceding EXTINF line`() {
        val content = """
            #EXTM3U
            #EXTINF:-1,ARD
            https://example.com/ard/master.m3u8
            #EXTINF:-1 tvg-id="z,1" group-title="TV",ZDF neo
            http://example.com/zdf/master.m3u8
            https://example.com/unnamed.ts
        """.trimIndent()
        assertEquals(
            listOf(
                M3uChannel("ARD", "https://example.com/ard/master.m3u8"),
                M3uChannel("ZDF neo", "http://example.com/zdf/master.m3u8"),
                M3uChannel("https://example.com/unnamed.ts", "https://example.com/unnamed.ts"),
            ),
            M3uPlaylist.parseChannels(content),
        )
    }

    @Test
    fun `bundled example playlist parses all channels`() {
        val file = listOf("src/main/res/raw/examples.m3u", "app/src/main/res/raw/examples.m3u")
            .map { java.io.File(it) }.first { it.exists() }
        val channels = M3uPlaylist.parseChannels(file.readText())
        assertEquals(41, channels.size)
        assertEquals(M3uChannel("ARD", "https://daserste-live.ard-mcdn.de/daserste/live/hls/de/master.m3u8"), channels.first())
        assertEquals("kika", channels.last().name)
    }
}
