package com.example.khuraak

import com.example.khuraak.domain.CartReader
import com.example.khuraak.domain.CartSession
import com.example.khuraak.domain.CartSource
import org.junit.Assert.assertEquals
import org.junit.Test

class CartSessionTest {
    private fun item(name: String, count: Int = 1) = CartReader.item(name, name, CartSource.SCREENSHOT, count)!!
    private val a = item("Amul Taaza milk 500 ml")
    private val b = item("Lays classic 52 g")
    private val c = item("Paneer 200 g")
    private val d = item("Coke 750 ml")

    private fun names(s: CartSession) = s.items.map { it.name }

    @Test fun scrollingKeepsRowsOutOfView() {
        val s = CartSession()
        s.update(listOf(a, b, c))
        s.update(listOf(c, d))                 // scrolled down: a and b out of view above
        assertEquals(listOf(a, b, c, d).map { it.name }, names(s))
    }

    @Test fun rowRemovedBetweenVisibleNeighboursIsDropped() {
        val s = CartSession()
        s.update(listOf(a, b, c))
        s.update(listOf(a, c))
        assertEquals(listOf(a.name, c.name), names(s))
    }

    @Test fun latestCountWins() {
        val s = CartSession()
        s.update(listOf(a, b))
        s.update(listOf(a, item("Lays classic 52 g", 3)))
        assertEquals(3, s.items[1].count)
    }

    @Test fun newRowKeepsCartOrder() {
        val s = CartSession()
        s.update(listOf(a, c))
        s.update(listOf(a, b, c))
        assertEquals(listOf(a, b, c).map { it.name }, names(s))
    }
}
