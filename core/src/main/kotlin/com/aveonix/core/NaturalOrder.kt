package com.aveonix.core

/** Case-insensitive order that reads digit runs as numbers: "track 2" before "track 10". */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            if (a[i].isAsciiDigit() && b[j].isAsciiDigit()) {
                val endA = digitsEnd(a, i)
                val endB = digitsEnd(b, j)
                val numberA = a.substring(i, endA).trimStart('0')
                val numberB = b.substring(j, endB).trimStart('0')
                // Compared as text so very long numbers cannot overflow.
                if (numberA.length != numberB.length) return numberA.length - numberB.length
                val order = numberA.compareTo(numberB)
                if (order != 0) return order
                i = endA
                j = endB
            } else {
                val order = a[i].lowercaseChar().compareTo(b[j].lowercaseChar())
                if (order != 0) return order
                i++
                j++
            }
        }
        val rest = (a.length - i) - (b.length - j)
        // Fall back to exact text so the order is total and stable.
        return if (rest != 0) rest else a.compareTo(b)
    }

    private fun Char.isAsciiDigit() = this in '0'..'9'

    private fun digitsEnd(text: String, from: Int): Int {
        var end = from
        while (end < text.length && text[end].isAsciiDigit()) end++
        return end
    }
}
