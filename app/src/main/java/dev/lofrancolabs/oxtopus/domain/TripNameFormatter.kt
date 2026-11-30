package dev.lofrancolabs.oxtopus.domain

object TripNameFormatter {

    fun capitalizeWords(input: String): String {
        if (input.isEmpty()) return input
        val out = StringBuilder(input.length)
        for (i in input.indices) {
            val ch = input[i]
            val atWordStart = i == 0 || input[i - 1].isWhitespace()
            out.append(if (atWordStart) ch.titlecaseChar() else ch)
        }
        return out.toString()
    }
}
