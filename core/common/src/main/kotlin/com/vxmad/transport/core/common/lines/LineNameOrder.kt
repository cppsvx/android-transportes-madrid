package com.vxmad.transport.core.common.lines

private val numberOrText = Regex("""\d+|\D+""")

/** Orders the names of the lines as people count them: C2, C2c, C10, and not C10, C2, C2c. */
val lineNameOrder: Comparator<String> = Comparator { one, other ->
    one.nameParts().zip(other.nameParts(), ::compareParts).firstOrNull { it != 0 }
        ?: one.length.compareTo(other.length)
}

private fun String.nameParts() = numberOrText.findAll(this).map { it.value }.toList()

private fun compareParts(one: String, other: String): Int {
    val number = one.toLongOrNull()
    val otherNumber = other.toLongOrNull()
    return if (number != null && otherNumber != null) {
        number.compareTo(otherNumber)
    } else {
        one.compareTo(other, ignoreCase = true)
    }
}
