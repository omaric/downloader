package utils

import java.util.*

class RandomString constructor(
    private val length: Int = 21,
    private val random: Random = Random(),
    private val symbols: String = alphaNumeric,
) {
    /**
     * Generate a random string. Stolen from stack overflow.
     */
    fun nextString(): String {
        for (idx in buf.indices) buf[idx] = symbols[random.nextInt(symbols.length)]
        return String(buf)
    }

    private val buf: CharArray

    init {
        require(length >= 1)
        require(symbols.length >= 2)
        buf = CharArray(length)
    }

    companion object {
        private const val upper = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        private val lower = upper.lowercase()
        private const val digits = "0123456789"
        private val alphaNumeric = upper + lower + digits
    }
}