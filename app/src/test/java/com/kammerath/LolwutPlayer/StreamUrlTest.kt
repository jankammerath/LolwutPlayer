package com.kammerath.LolwutPlayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlTest {
    @Test
    fun `missing scheme defaults to http`() {
        assertEquals("http://10.0.2.2:8080/a.ts", StreamUrl.normalize("  10.0.2.2:8080/a.ts "))
    }

    @Test
    fun `invalid input is rejected`() {
        assertNull(StreamUrl.normalize(""))
        assertNull(StreamUrl.normalize("ftp://host/a.ts"))
        assertNull(StreamUrl.normalize("http://exa mple.com"))
    }

    @Test
    fun `stream types are detected from the path`() {
        assertTrue(StreamUrl.isM3uPlaylist("http://h/list.M3U?token=1"))
        assertFalse(StreamUrl.isM3uPlaylist("http://h/list.m3u8"))
        assertTrue(StreamUrl.isHls("https://h/master.m3u8"))
        assertTrue(StreamUrl.isTransportStream("http://h/video.ts"))
    }
}
