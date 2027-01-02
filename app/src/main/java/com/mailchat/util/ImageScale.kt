package com.mailchat.util

import kotlin.math.roundToInt

/** Pure dimension calculation used by the poll/checklist image picker. */
object ImageScale {
    /**
     * Returns the target bitmap dimensions. In exact-width mode the image is scaled (or enlarged)
     * to [targetWidth], while the height keeps the source aspect ratio.
     */
    fun dimensions(width: Int, height: Int, targetWidth: Int, exactWidth: Boolean): Pair<Int, Int> {
        require(width > 0 && height > 0 && targetWidth > 0) { "Image dimensions must be positive" }
        val newWidth = if (exactWidth || width > targetWidth) targetWidth else width
        val newHeight = if (newWidth == width) {
            height
        } else {
            (height.toDouble() * newWidth.toDouble() / width.toDouble())
                .roundToInt()
                .coerceAtLeast(1)
        }
        return newWidth to newHeight
    }
}
