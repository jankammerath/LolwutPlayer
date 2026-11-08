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
}
