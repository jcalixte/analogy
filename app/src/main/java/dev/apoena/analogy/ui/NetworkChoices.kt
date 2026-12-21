package dev.apoena.analogy.ui

data class NetworkChoice(val ssid: String, val note: Note? = null) {
    enum class Note { CONNECTED, HOME, TYPED }
}

/**
 * The rows of the Home Networks list for a given filter.
 *
 * A filter that names no listed network exactly is itself offered as a choice. Without location
 * nothing can be listed at all, and a hidden network never is, so typing has to stay a way in.
 * The exact match is case-sensitive because a Home Network is: "attic" is not "Attic".
 */
fun networkChoices(
    connected: String?,
    homes: Collection<String>,
    nearby: List<String>,
    query: String,
): List<NetworkChoice> {
    val known = buildList {
        connected?.let { add(NetworkChoice(it, NetworkChoice.Note.CONNECTED)) }
        homes.forEach { add(NetworkChoice(it, NetworkChoice.Note.HOME)) }
        nearby.forEach { add(NetworkChoice(it)) }
    }.distinctBy { it.ssid }

    val typed = query.trim()
    if (typed.isEmpty()) return known

    val matching = known.filter { it.ssid.contains(typed, ignoreCase = true) }
    return if (known.any { it.ssid == typed }) {
        matching
    } else {
        matching + NetworkChoice(typed, NetworkChoice.Note.TYPED)
    }
}

/** "Attic", "Attic or Cabin", "Attic, Cabin or Gite", in a stable order. */
fun homeNetworkNames(homes: Collection<String>, conjunction: String = "or"): String {
    val names = homes.sorted()
    return when (names.size) {
        0 -> ""
        1 -> names.single()
        else -> names.dropLast(1).joinToString(", ") + " $conjunction " + names.last()
    }
}
