package com.example

import com.example.data.model.SingleTapZone
import com.example.data.model.TapZoneConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TapZoneConfigTest {

    @Test
    fun `defaults use thin long edge pills and 100 percent transparency`() {
        val config = TapZoneConfig()
        assertEquals(100f, config.transparencyPercent, 0.001f)

        assertTrue(config.prevZone.widthFraction < 0.12f)
        assertTrue(config.prevZone.heightFraction >= 0.5f)
        assertTrue(config.prevZone.xFraction < 0.05f)

        assertTrue(config.nextZone.widthFraction < 0.12f)
        assertTrue(config.nextZone.heightFraction >= 0.5f)
        assertTrue(config.nextZone.xFraction > 0.85f)
    }

    @Test
    fun `zones allow partial off-edge placement and clamp width and height safely`() {
        val custom = TapZoneConfig(
            prevZone = SingleTapZone(
                xFraction = -0.05f,
                yFraction = -0.05f,
                widthFraction = 0.10f,
                heightFraction = 0.40f
            ),
            nextZone = SingleTapZone(
                xFraction = 0.96f,
                yFraction = 0.70f,
                widthFraction = 0.50f,
                heightFraction = 0.98f
            ),
            transparencyPercent = 45f
        ).clamped()

        assertTrue(custom.prevZone.xFraction < 0f)
        assertTrue(custom.prevZone.yFraction < 0f)
        assertEquals(0.32f, custom.nextZone.widthFraction, 0.001f)
        assertEquals(0.92f, custom.nextZone.heightFraction, 0.001f)
        assertEquals(45f, custom.transparencyPercent, 0.001f)
    }

    @Test
    fun `defaults are mirrored and mirrored helper normalizes asymmetric zones`() {
        val defaults = TapZoneConfig()
        assertTrue(defaults.isMirrored())
        assertEquals(defaults.prevZone.xFraction, defaults.nextZone.rightEdgeInset, 0.0001f)

        val asymmetric = TapZoneConfig(
            prevZone = SingleTapZone(
                xFraction = 0.01f,
                yFraction = 0.14f,
                widthFraction = 0.06f,
                heightFraction = 0.72f
            ),
            nextZone = SingleTapZone(
                xFraction = 0.86f,
                yFraction = 0.26f,
                widthFraction = 0.10f,
                heightFraction = 0.48f
            ),
            transparencyPercent = 60f
        )
        val synced = asymmetric.mirrored()

        assertTrue(synced.isMirrored())
        assertEquals(synced.prevZone.xFraction, synced.nextZone.rightEdgeInset, 0.0001f)
        assertEquals(synced.prevZone.widthFraction, synced.nextZone.widthFraction, 0.0001f)
        assertEquals(synced.prevZone.heightFraction, synced.nextZone.heightFraction, 0.0001f)
        assertEquals(synced.prevZone.yFraction, synced.nextZone.yFraction, 0.0001f)
        assertEquals(60f, synced.transparencyPercent, 0.001f)
    }
}
