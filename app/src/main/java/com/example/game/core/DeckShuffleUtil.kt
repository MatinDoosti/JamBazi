package com.example.game.core

import java.security.MessageDigest

/**
 * بُردار بر زدن کاملاً قطعی و بدون سوگیری مدولو (Unbiased Rejection Sampling با SHA-256).
 */
object DeckShuffleUtil {
    private const val DOMAIN_PREFIX = "JAMBAZI-SHUFFLE-V1"

    fun <T> shuffleDeterministic(
        items: List<T>,
        seed: ByteArray,
        label: String
    ): List<T> {
        if (items.size <= 1) return items.toList()
        val mutable = items.toMutableList()
        val counterBuf = ByteArray(4)
        var counter = 0
        for (i in mutable.size - 1 downTo 1) {
            val j = nextUnbiasedInt(seed, label, i + 1) {
                val c = counter++
                counterBuf[0] = (c ushr 24).toByte()
                counterBuf[1] = (c ushr 16).toByte()
                counterBuf[2] = (c ushr 8).toByte()
                counterBuf[3] = c.toByte()
                counterBuf
            }
            val tmp = mutable[i]
            mutable[i] = mutable[j]
            mutable[j] = tmp
        }
        return mutable
    }

    /**
     * تولید عدد تصادفی یکنواخت در بازه `[0, bound)` بدون سوگیری مدولو (Rejection Sampling).
     */
    fun nextUnbiasedInt(
        seed: ByteArray,
        label: String,
        bound: Int,
        nextCounterBytes: () -> ByteArray
    ): Int {
        require(bound > 0) { "bound must be > 0, got $bound" }
        if (bound == 1) return 0
        val labelBytes = label.toByteArray(Charsets.UTF_8)
        val domainBytes = DOMAIN_PREFIX.toByteArray(Charsets.UTF_8)
        val uBound = bound.toLong()
        val limit = (0x1_0000_0000L / uBound) * uBound
        while (true) {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(domainBytes)
            md.update(seed)
            md.update(labelBytes)
            md.update(nextCounterBytes())
            val digest = md.digest()
            var offset = 0
            while (offset + 4 <= digest.size) {
                val v = ((digest[offset].toLong() and 0xFFL) shl 24) or
                    ((digest[offset + 1].toLong() and 0xFFL) shl 16) or
                    ((digest[offset + 2].toLong() and 0xFFL) shl 8) or
                    (digest[offset + 3].toLong() and 0xFFL)
                if (v < limit) {
                    return (v % uBound).toInt()
                }
                offset += 4
            }
        }
    }
}
