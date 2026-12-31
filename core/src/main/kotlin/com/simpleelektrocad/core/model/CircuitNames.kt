package com.simpleelektrocad.core.model

/**
 * The name of a circuit as it stands under its breaker and next to its tag in every table: "Stopcontacten keuken".
 * The user's own label wins; without one (or when it only names a room) the name says what hangs on the circuit.
 */
fun Block.circuitName(): String {
    val own = label.trim()
    children.firstOrNull { it.type == BlockType.VERDEELBORD }?.let { board ->
        if (own.isEmpty() || own.equals(board.label.trim(), ignoreCase = true)) return "Voeding ${board.label.ifBlank { "onderverdeelbord" }}"
    }
    val rooms = rooms()
    if (own.isNotEmpty() && rooms.none { it.equals(own, ignoreCase = true) }) return own
    val what = circuitKinds()
    if (what.isEmpty()) return own
    val where = when {
        own.isNotEmpty() -> own.asPlace()
        rooms.isEmpty() -> ""
        rooms.size <= 2 -> rooms.joinToString(", ") { it.asPlace() }
        else -> rooms.take(2).joinToString(", ") { it.asPlace() } + " e.a."
    }
    return listOf(what, where).filter { it.isNotEmpty() }.joinToString(" ")
}

/** "-F1 – Stopcontacten keuken": the tag with the name of the circuit. */
fun Block.circuitTitle(tag: String?): String = listOfNotNull(tag?.ifBlank { null }, circuitName().ifBlank { null }).joinToString(" – ")

/** What a circuit feeds: "Stopcontacten + verlichting", "Oven". */
private fun Block.circuitKinds(): String {
    var loads = consumers()
    // an inverter is there for its panels and battery: these name the circuit
    if (loads.any { it.type.isDcSource }) loads = loads.filter { it.type != BlockType.OMVORMER }
    val kinds = loads.map { b ->
        when {
            b.type == BlockType.STOPCONTACT -> if (loads.filter { it.type == BlockType.STOPCONTACT }.sumOf { it.count } > 1) "Stopcontacten" else "Stopcontact"
            b.type.isLight -> "Verlichting"
            b.type == BlockType.DIVERS -> b.label.ifBlank { b.type.nl }
            else -> b.type.nl
        }
    }.distinct()
    val shown = if (kinds.size > 3) kinds.take(2) + "…" else kinds
    return shown.mapIndexed { i, k -> if (i == 0) k else k.replaceFirstChar { it.lowercase() } }.joinToString(" + ").replace(" + …", " …")
}

/** A room inside a name: "Keuken" becomes "keuken", "APP_ZOLDER" stays. */
private fun String.asPlace(): String = trim().let { s -> if (s.length > 1 && s[1].isUpperCase()) s else s.replaceFirstChar { it.lowercase() } }
