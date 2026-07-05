package com.save.uimnotifier.star

/** Matches the Star Miners server schema: GET /stars -> [{location, world, minTime, maxTime}] */
data class Star(
    val location: Int,      // 0-14, region id
    val world: Int,         // 301-581
    val minTime: Long,      // unix seconds - earliest landing
    val maxTime: Long       // unix seconds - latest landing
) {
    val key get() = "$world-$minTime"

    fun regionName(): String = REGION_NAMES.getOrElse(location) { "Unknown" }

    /** Landed if the earliest landing time has passed. */
    fun hasLanded(now: Long = System.currentTimeMillis() / 1000) = now >= minTime

    /** Consider stale ~2h after max landing (star waves are ~90m + mine time). */
    fun isStale(now: Long = System.currentTimeMillis() / 1000) = now > maxTime + 2 * 3600

    companion object {
        // Index = location id, from the Star Miners RuneLite plugin's location enum
        val REGION_NAMES = listOf(
            "Asgarnia",                 // 0
            "Crandor/Karamja",          // 1
            "Feldip/Isle of Souls",     // 2
            "Fossil Isl/Mos Le'H",      // 3
            "Fremennik/Lunar",          // 4
            "Great Kourend",            // 5
            "Kandarin",                 // 6
            "Kebos Lowlands",           // 7
            "Kharidian Desert",         // 8
            "Misthalin",                // 9
            "Morytania",                // 10
            "Piscatoris/Gnome",         // 11
            "Tirannwn",                 // 12
            "Wilderness",               // 13
            "Unknown"                   // 14
        )
    }
}
