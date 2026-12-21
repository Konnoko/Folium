package com.example

import com.example.data.model.SingleTapZone
import com.example.data.model.TapZoneConfig
import com.example.data.model.TapZoneShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TapZoneConfigTest {

    @Test
    fun `defaults use thin long edge rectangles and 100 percent transparency`() {
        val config = TapZoneConfig()
        assertEquals(100f, config.transparencyPercent, 0.001f)
        assertEquals(TapZoneShape.RECTANGLE, config.prevZone.shape)
        assertEquals(TapZoneShape.RECTANGLE, config.nextZone.shape)

        assertTrue(config.prevZone.widthFraction < 0.12f)
        assertTrue(config.prevZone.heightFraction >= 0.5f)
        assertTrue(config.prevZone.xFraction < 0.05f)

        assertTrue(config.nextZone.widthFraction < 0.12f)
        assertTrue(config.nextZone.heightFraction >= 0.5f)
        assertTrue(config.nextZone.xFraction > 0.85f)
    }

    @Test
    fun `zones allow partial off-edge placement and independent shapes`() {
        val custom = TapZoneConfig(
            prevZone = SingleTapZone(
                xFraction = -0.05f,
                yFraction = -0.10f,
                widthFraction = 0.10f,
                heightFraction = 0.40f,
                shape = TapZoneShape.PILL
            ),
            nextZone = SingleTapZone(
                xFraction = 0.96f,
                yFraction = 0.70f,
                widthFraction = 0.10f,
                heightFraction = 0.50f,
                shape = TapZoneShape.ROUNDED
            ),
            transparencyPercent = 45f
        ).clamped()

        assertTrue(custom.prevZone.xFraction < 0f)
        assertTrue(custom.prevZone.yFraction < 0f)
        assertTrue(custom.nextZone.xFraction + custom.nextZone.widthFraction > 1f)
        assertTrue(custom.nextZone.yFraction + custom.nextZone.heightFraction > 1f)
        assertEquals(TapZoneShape.PILL, custom.prevZone.shape)
        assertEquals(TapZoneShape.ROUNDED, custom.nextZone.shape)
        assertEquals(45f, custom.transparencyPercent, 0.001f)
    }
}
