package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendedDpiTest {
    @Test
    fun fhd_60hz_recommends_around_420() {
        val rec = RecommendedDpi.calculate(432, 1080, 2340, 60f)
        assertTrue("Expected ~420 range, got ${rec.recommendedDpi}", rec.recommendedDpi in 400..440)
    }

    @Test
    fun fhd_120hz_slightly_lower() {
        val rec60 = RecommendedDpi.calculate(420, 1080, 2340, 60f)
        val rec120 = RecommendedDpi.calculate(420, 1080, 2340, 120f)
        assertTrue(rec120.recommendedDpi < rec60.recommendedDpi)
    }

    @Test
    fun qhd_recommends_higher() {
        val rec = RecommendedDpi.calculate(480, 1440, 3200, 60f)
        assertTrue("Expected >= 480, got ${rec.recommendedDpi}", rec.recommendedDpi >= 480)
    }

    @Test
    fun invalid_dpi_returns_same() {
        val rec = RecommendedDpi.calculate(50, 1080, 2340, 60f)
        assertEquals(50, rec.recommendedDpi)
        assertEquals(0, rec.delta)
    }

    @Test
    fun smallest_width_calculation_sane() {
        val sw = RecommendedDpi.smallestWidthDp(420, 1080, 2340)
        assertTrue("Expected ~411dp, got $sw", sw in 380..440)
    }
}
