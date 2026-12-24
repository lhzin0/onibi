package eu.kanade.tachiyomi.util.manga

/**
 * What a cover looks like, in 128 bits: whether each part of it is darker than the next one to the right and than the
 * one below. Another size, quality or brightness and the small logos of the groups barely change it.
 */
internal data class CoverFingerprint(val across: Long, val down: Long) {

    /** Out of 128. The same cover stays below 20 even when it's cropped, and different ones start close to 50 */
    fun differenceFrom(other: CoverFingerprint): Int =
        (across xor other.across).countOneBits() + (down xor other.down).countOneBits()

    companion object {
        const val MAX_DIFFERENCE = 24

        /** The parts that are compared on each side, plus one for the last of them to be compared to */
        private const val SIDE = 9

        /** In levels of grey, for a cover that is all of one color */
        private const val MIN_CONTRAST = 12

        /**
         * @param pixels of the cover, row by row. A small image is enough, as long as it has a few of them per part
         * @return null when there's nothing to tell it by, as in a blank image
         */
        fun of(pixels: IntArray, width: Int, height: Int): CoverFingerprint? {
            if (width < SIDE || height < SIDE) return null
            val sums = LongArray(SIDE * SIDE)
            val counts = IntArray(SIDE * SIDE)
            for (y in 0 until height) {
                val row = y * SIDE / height * SIDE
                for (x in 0 until width) {
                    val part = row + x * SIDE / width
                    sums[part] += greyOf(pixels[y * width + x])
                    counts[part]++
                }
            }
            val greys = IntArray(sums.size) { (sums[it] / counts[it]).toInt() }
            if (greys.max() - greys.min() < MIN_CONTRAST * GREY_SCALE) return null

            var across = 0L
            var down = 0L
            for (y in 0 until SIDE - 1) {
                for (x in 0 until SIDE - 1) {
                    val bit = 1L shl (y * (SIDE - 1) + x)
                    val grey = greys[y * SIDE + x]
                    if (grey < greys[y * SIDE + x + 1]) across = across or bit
                    if (grey < greys[(y + 1) * SIDE + x]) down = down or bit
                }
            }
            return CoverFingerprint(across, down)
        }

        private const val GREY_SCALE = 1000

        /** As bright as the eye sees it, in thousandths */
        private fun greyOf(color: Int): Int =
            299 * (color shr 16 and 0xFF) + 587 * (color shr 8 and 0xFF) + 114 * (color and 0xFF)
    }
}
