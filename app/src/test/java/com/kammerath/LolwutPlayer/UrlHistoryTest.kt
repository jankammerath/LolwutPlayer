package com.kammerath.LolwutPlayer

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlHistoryTest {
    @Test
    fun `newest url goes first`() {
        assertEquals(listOf("b", "a"), UrlHistory.push(listOf("a"), "b"))
    }

    @Test
    fun `replaying a url moves it to the top without duplicating`() {
        assertEquals(listOf("b", "a", "c"), UrlHistory.push(listOf("a", "b", "c"), "b"))
    }

    @Test
    fun `history is capped at eight entries`() {
        val full = (1..8).map { "u$it" }
        val updated = UrlHistory.push(full, "new")
        assertEquals(8, updated.size)
        assertEquals("new", updated.first())
        assertEquals("u7", updated.last())
    }

    @Test
    fun `encode and decode round trip`() {
        val list = listOf("http://a/x.m3u", "https://b/y.ts")
        assertEquals(list, UrlHistory.decode(UrlHistory.encode(list)))
        assertEquals(emptyList<String>(), UrlHistory.decode(null))
    }
}
