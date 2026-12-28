package io.ak1.paper.domain.util

/**
 * Fractional order keys for block ordering. Keys are base-62 strings compared
 * lexicographically — the alphabet is in ASCII order, so Kotlin's String
 * comparison and SQLite's BINARY collation agree. [between] always finds a key
 * strictly between its bounds (growing one character when the gap is tight),
 * so inserting a block between neighbours never renumbers other rows — which
 * matters because every touched row is sync traffic.
 */
object OrderKeys {

    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private const val BASE = ALPHABET.length

    /** Key for the first block of an empty note. */
    val FIRST: String = between(null, null)

    /**
     * True when [key] can safely bound [between]. Synced rows are untrusted
     * input: a corrupt or malicious orderKey must degrade to "regenerate this
     * key", never to a crash loop in the editor.
     */
    fun isUsable(key: String): Boolean =
        key.isNotEmpty() && key.all { ALPHABET.indexOf(it) >= 0 } && key.last() != ALPHABET[0]

    private fun digit(c: Char): Int {
        val d = ALPHABET.indexOf(c)
        require(d >= 0) { "invalid order-key character: '$c'" }
        return d
    }

    /**
     * A key strictly between [prev] and [next]; null bounds mean the open
     * start/end. Append = between(lastKey, null), prepend = between(null,
     * firstKey).
     */
    fun between(prev: String?, next: String?): String {
        val a = prev.orEmpty()
        require(next == null || a < next) { "order keys out of order: '$prev' >= '$next'" }
        // Keys produced here never end with the lowest digit; a foreign key
        // that does has no room below it at its own length.
        require(next == null || next.last() != ALPHABET[0]) { "unsupported order key (trailing '0'): '$next'" }
        val result = StringBuilder()
        var i = 0
        while (true) {
            // Exhausted bounds act as 0 (inclusive low) and BASE (exclusive high).
            val lo = if (i < a.length) digit(a[i]) else 0
            val hi = if (next != null && i < next.length) digit(next[i]) else BASE
            if (hi - lo > 1) {
                result.append(ALPHABET[(lo + hi) / 2])
                return result.toString()
            }
            result.append(ALPHABET[lo])
            i++
        }
    }
}
