package com.liquidglass.tvlauncher.logic

/**
 * One entry per focus slot. Changing focus writes the old slot and the new slot.
 */
class FocusSlots {
    private val flags = HashMap<Int, Boolean>()
    private var current: Int = key(Zone.Row, 0)

    init {
        flags[current] = true
    }

    fun select(zone: Zone, index: Int) {
        val next = key(zone, index)
        if (next == current) return
        flags[current] = false
        flags[next] = true
        current = next
    }

    fun isFocused(zone: Zone, index: Int): Boolean = flags[key(zone, index)] == true

    companion object {
        fun key(zone: Zone, index: Int): Int = zone.ordinal * 10_000 + index
    }
}
