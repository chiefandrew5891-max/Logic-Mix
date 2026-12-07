package com.akynex.logicmix.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSamplingTest {
    @Test fun neverDecodesBelowTheDisplayedSize() {
        for (src in listOf(1312 to 1199, 1254 to 1254, 2172 to 724, 1024 to 1024)) for (req in listOf(24, 48, 96, 200, 400, 640, 1000, 2000)) {
            val s = ImageSampling.sampleSize(src.first, src.second, req, req)
            assertTrue(s >= 1 && (s and (s - 1)) == 0)
            if (s > 1) assertTrue(src.first / s >= req && src.second / s >= req)
            // and it is the largest such power of two
            assertTrue(src.first / (s * 2) < req || src.second / (s * 2) < req)
        }
    }

    @Test fun concreteCases() {
        assertEquals(1, ImageSampling.sampleSize(1312, 1199, 1312, 1199))
        assertEquals(32, ImageSampling.sampleSize(1312, 1199, 24, 24)) // GoldStar 24 dp icon: 41 x 37 px instead of 6 MB
        assertEquals(2, ImageSampling.sampleSize(1312, 1199, 300, 300))
        assertEquals(1, ImageSampling.sampleSize(100, 100, 400, 400))
        assertEquals(1, ImageSampling.sampleSize(0, 0, 10, 10))
        assertEquals(1, ImageSampling.sampleSize(100, 100, 0, 10))
    }
}
