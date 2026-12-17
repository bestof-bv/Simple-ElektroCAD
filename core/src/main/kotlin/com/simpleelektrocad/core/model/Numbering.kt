package com.simpleelektrocad.core.model

/**
 * Belgian-style numbering: circuits get letters (A, B, C, … Z, AA, AB …),
 * the items inside a circuit get "A.1", "A.2", … in drawing order.
 */
object Numbering {
    fun letter(i: Int): String {
        var n = i
        val sb = StringBuilder()
        do {
            sb.insert(0, 'A' + (n % 26))
            n = n / 26 - 1
        } while (n >= 0)
        return sb.toString()
    }

    fun compute(root: Block): Map<String, String> {
        val result = HashMap<String, String>()
        root.circuits().forEachIndexed { i, k ->
            val l = letter(i)
            result[k.id] = l
            k.descendants().forEachIndexed { j, b -> result[b.id] = "$l.${j + 1}" }
        }
        return result
    }
}
