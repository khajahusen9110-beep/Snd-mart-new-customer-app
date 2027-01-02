package com.example.ui

import com.example.ui.components.BlockTints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BlockTintsTest {
  @Test fun neighboursDifferAndAShopKeepsItsColour() {
    val first = (1..24).map { BlockTints.of("tint-test-$it") }
    first.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
    assertEquals(8, first.take(8).toSet().size)
    assertEquals(first, (1..24).map { BlockTints.of("tint-test-$it") })
  }
}
