package io.ak1.paper.domain.util

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OrderKeysTest {

    private fun assertBetween(prev: String?, next: String?) {
        val key = OrderKeys.between(prev, next)
        if (prev != null) assertTrue(prev < key, "'$key' !> '$prev'")
        if (next != null) assertTrue(key < next, "'$key' !< '$next'")
    }

    @Test
    fun firstKeyIsUsableInBothDirections() {
        assertBetween(null, OrderKeys.FIRST)
        assertBetween(OrderKeys.FIRST, null)
    }

    @Test
    fun appendChainStaysStrictlyIncreasing() {
        var last = OrderKeys.FIRST
        repeat(200) {
            val next = OrderKeys.between(last, null)
            assertTrue(last < next)
            last = next
        }
    }

    @Test
    fun prependChainStaysStrictlyDecreasing() {
        var first = OrderKeys.FIRST
        repeat(200) {
            val prev = OrderKeys.between(null, first)
            assertTrue(prev < first)
            first = prev
        }
    }

    @Test
    fun repeatedMidInsertionNeverCollides() {
        // Worst case for fractional keys: always inserting into the same gap.
        var lo = OrderKeys.FIRST
        var hi = OrderKeys.between(lo, null)
        repeat(200) {
            val mid = OrderKeys.between(lo, hi)
            assertTrue(lo < mid && mid < hi, "'$lo' < '$mid' < '$hi' violated")
            // alternate which side the new key lands on
            if (it % 2 == 0) lo = mid else hi = mid
        }
    }

    @Test
    fun insertingBetweenEveryAdjacentPairKeepsTotalOrder() {
        var keys = mutableListOf(OrderKeys.FIRST)
        repeat(5) { keys.add(OrderKeys.between(keys.last(), null)) }
        repeat(4) {
            val grown = mutableListOf<String>()
            keys.zipWithNext().forEach { (a, b) ->
                grown.add(a)
                grown.add(OrderKeys.between(a, b))
            }
            grown.add(keys.last())
            keys = grown
        }
        assertTrue(keys == keys.sorted() && keys.toSet().size == keys.size)
    }

    @Test
    fun outOfOrderBoundsAreRejected() {
        assertFailsWith<IllegalArgumentException> { OrderKeys.between("b", "a") }
        assertFailsWith<IllegalArgumentException> { OrderKeys.between("a", "a") }
    }

    @Test
    fun invalidCharactersAreRejected() {
        assertFailsWith<IllegalArgumentException> { OrderKeys.between("a!", "b") }
    }
}
