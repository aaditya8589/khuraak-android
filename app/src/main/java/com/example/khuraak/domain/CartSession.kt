package com.example.khuraak.domain

/**
 * A grocery app only shows the cart rows that are on screen. While the user scrolls, this
 * remembers rows seen earlier and drops rows that were removed.
 *
 * A known row missing from the latest view counts as removed only when rows on both sides of
 * it (in cart order) are visible; otherwise it's just scrolled out of view.
 */
class CartSession {
    private val order = mutableListOf<String>()
    private val byKey = LinkedHashMap<String, CartItem>()

    val items: List<CartItem> get() = order.mapNotNull { byKey[it] }

    fun clear() { order.clear(); byKey.clear() }

    fun update(visible: List<CartItem>) {
        val keys = visible.map(::key)
        val visibleSet = keys.toSet()
        // Removed rows: neighbours above and below are on screen, the row itself isn't.
        val removed = order.filter { k ->
            k !in visibleSet && run {
                val i = order.indexOf(k)
                order.take(i).any { it in visibleSet } && order.drop(i + 1).any { it in visibleSet }
            }
        }
        removed.forEach { order.remove(it); byKey.remove(it) }

        // Insert new rows next to the visible row they follow, keeping cart order.
        var anchor = -1
        for ((k, item) in keys.zip(visible)) {
            val at = order.indexOf(k)
            if (at >= 0) {
                anchor = at
            } else {
                order.add(anchor + 1, k)
                anchor += 1
            }
            byKey[k] = item          // latest count and size win
        }
    }

    private fun key(i: CartItem) = i.name.lowercase().replace(Regex("[^a-z0-9]"), "")
}
