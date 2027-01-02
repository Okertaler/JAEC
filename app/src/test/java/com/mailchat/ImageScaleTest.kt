package com.mailchat

import com.mailchat.util.ImageScale
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageScaleTest {

    @Test
    fun exactWidthKeepsAspectRatioAndRoundsHeight() {
        assertEquals(500 to 250, ImageScale.dimensions(1000, 500, 500, exactWidth = true))
        assertEquals(500 to 1167, ImageScale.dimensions(333, 777, 500, exactWidth = true))
    }

    @Test
    fun exactWidthAlsoEnlargesSmallImages() {
        assertEquals(500 to 250, ImageScale.dimensions(200, 100, 500, exactWidth = true))
        assertEquals(500 to 500, ImageScale.dimensions(500, 500, 500, exactWidth = true))
    }

    @Test
    fun regularCompressionDoesNotEnlarge() {
        assertEquals(200 to 100, ImageScale.dimensions(200, 100, 500, exactWidth = false))
        assertEquals(500 to 250, ImageScale.dimensions(1000, 500, 500, exactWidth = false))
    }
}
