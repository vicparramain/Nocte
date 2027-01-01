package com.nocte.tv.quick

/** A Wi-Fi as the panel lists it: its [signal] where it is near, whether it is [open] to anyone, and what the TV keeps it by ([kept]). */
data class Network(val name: String, val signal: Signal? = null, val open: Boolean = false, val kept: List<Int> = emptyList(),
                   val here: Boolean = false)

/** The Wi-Fi's page: its networks, and whether they are still being looked for. */
data class NetworksState(val looking: Boolean = false, val found: List<Network> = emptyList())

/**
 * The Wi-Fi's networks as Android's shell tells them (`cmd wifi`, over NocteOS's own adb): the ones near, and the ones the TV
 * keeps. Pure, tested. Their names are for the screen alone: never logged, nor kept.
 */
object Networks {
    const val SCAN = "cmd wifi start-scan"
    const val NEAR = "cmd wifi list-scan-results"
    const val KEPT = "cmd wifi list-networks"
    fun forget(id: Int) = "cmd wifi forget-network $id"

    /** What was heard of a network: the strongest of its antennas. */
    data class Heard(val name: String, val rssi: Int, val open: Boolean)

    // BSSID, frequency, strength (each antenna's after it), age, the name in its 32 columns, what it asks for
    private val HEARD = Regex("""^\s*(?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}\s+\d+\s+(-?\d+)(?:\([^)]*\))?\s+\S+\s{4}(.*?)\s*((?:\[[^\]]*])+)\s*$""")
    // Its number, its name in its columns, how it is locked
    private val KEEPS = Regex("""^(\d+)\s+(\S.*?)\s+(\S+)$""")
    private val LOCKS = Regex("WPA|WEP|PSK|SAE|EAP|RSN")

    fun near(text: String): List<Heard> = text.lineSequence().mapNotNull { line ->
        val (rssi, name, asks) = HEARD.matchEntire(line.trimEnd())?.destructured ?: return@mapNotNull null
        name.trim().takeIf { it.isNotEmpty() }?.let { Heard(it, rssi.toInt(), !LOCKS.containsMatchIn(asks)) }
    }.groupBy { it.name }.map { (_, same) -> same.maxBy { it.rssi } }.sortedByDescending { it.rssi }

    /** The networks kept, by name; one Android keeps twice (WPA2 and WPA3) has one number, one with two passwords has two. */
    fun kept(text: String): Map<String, List<Int>> = text.lineSequence().mapNotNull { line ->
        val (id, name) = KEEPS.matchEntire(line.trim())?.destructured ?: return@mapNotNull null
        name to id.toInt()
    }.groupBy({ it.first }, { it.second }).mapValues { it.value.distinct() }

    /** One list: the one in use ([here]), the kept ones, those near first, then the others near, the strongest first. */
    fun list(near: List<Heard>, kept: Map<String, List<Int>>, here: String?, signal: (Int) -> Signal?): List<Network> {
        val heard = near.associateBy { it.name }
        val names = listOfNotNull(here) + kept.keys.sortedByDescending { heard[it]?.rssi ?: Int.MIN_VALUE } + near.map { it.name }
        return names.distinct().map { name ->
            val one = heard[name]
            Network(name, one?.let { signal(it.rssi) }, one?.open ?: false, kept[name].orEmpty(), name == here)
        }
    }
}
