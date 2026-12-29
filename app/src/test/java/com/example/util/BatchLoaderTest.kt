package com.example.util

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BatchLoaderTest {
    @Test fun `asked together is one request`() = runTest {
        val asked = mutableListOf<List<Int>>()
        val l = BatchLoader<Int, String>(backgroundScope) { ids -> asked += ids; ids.associateWith { "v$it" } }
        val got = (1..30).map { async { l.load(it) } }.awaitAll()
        assertEquals((1..30).map { "v$it" }, got)
        assertEquals(listOf((1..30).toList()), asked)
    }

    @Test fun `the same id is asked once, also while the request runs`() = runTest {
        val asked = mutableListOf<List<Int>>()
        val l = BatchLoader<Int, String>(backgroundScope) { ids -> asked += ids; delay(500); ids.associateWith { "v$it" } }
        val a = async { l.load(1) }; val b = async { l.load(1) }; delay(200); val c = async { l.load(1) }
        assertEquals(listOf("v1", "v1", "v1"), listOf(a, b, c).awaitAll())
        assertEquals(listOf(listOf(1)), asked)
    }

    @Test fun `long lists are cut in parts`() = runTest {
        val sizes = mutableListOf<Int>()
        val l = BatchLoader<Int, Int>(backgroundScope, maxBatch = 50) { ids -> sizes += ids.size; ids.associateWith { it } }
        assertEquals((1..120).toList(), (1..120).map { async { l.load(it) } }.awaitAll())
        assertEquals(listOf(50, 50, 20), sizes)
    }

    @Test fun `no answer is null and is asked again the next time`() = runTest {
        var n = 0
        val l = BatchLoader<Int, String>(backgroundScope) { ids -> if (++n == 1) error("no internet") else ids.associateWith { "v$it" } }
        assertNull(l.load(1)); assertEquals("v1", l.load(1)); assertEquals(2, n)
    }
}
