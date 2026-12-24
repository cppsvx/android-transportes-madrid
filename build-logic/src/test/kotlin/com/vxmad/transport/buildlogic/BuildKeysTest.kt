package com.vxmad.transport.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BuildKeysTest {
    private val keys = BuildKeys("debug.MAP_KEY=for-debug\nrelease.MAP_KEY=for-release")

    @Test
    fun `each build type reads its own key`() {
        assertEquals("for-debug", keys.get("debug", "MAP_KEY"))
        assertEquals("for-release", keys.get("release", "MAP_KEY"))
    }

    @Test
    fun `a missing key is empty in debug`() {
        assertEquals("", keys.get("debug", "OTHER"))
    }

    @Test
    fun `a missing key is an error in release`() {
        assertThrows(IllegalArgumentException::class.java) { keys.get("release", "OTHER") }
    }

    @Test
    fun `values lists every value`() {
        assertEquals(setOf("for-debug", "for-release"), keys.values)
    }

    @Test
    fun `spaces around a value are not part of it`() {
        val padded = BuildKeys("release.MAP_KEY =  for-release \t")

        assertEquals("for-release", padded.get("release", "MAP_KEY"))
        assertEquals(setOf("for-release"), padded.values)
    }
}
