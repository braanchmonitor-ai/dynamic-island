package com.dynamicisland

import com.dynamicisland.battery.PowerPolicy
import com.dynamicisland.settings.IslandSettings
import com.dynamicisland.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PureLogicTest {
    @Test fun clockFormatsMinutesAndHours() {
        assertEquals("00:05", TimeFormat.clock(5))
        assertEquals("02:05", TimeFormat.clock(125))
        assertEquals("1:01:01", TimeFormat.clock(3661))
        assertEquals("00:00", TimeFormat.clock(-3))
    }

    @Test fun chronoCountUpAndDown() {
        assertEquals(125, TimeFormat.chronoSeconds(base = 0, countDown = false, now = 125_400))
        assertEquals(10, TimeFormat.chronoSeconds(base = 10_000, countDown = true, now = 0))
        assertEquals(1, TimeFormat.chronoSeconds(base = 10_000, countDown = true, now = 9_100))
        assertEquals(0, TimeFormat.chronoSeconds(base = 10_000, countDown = true, now = 20_000))
    }

    @Test fun mediaPositionExtrapolatesWhilePlayingAndClamps() {
        assertEquals(5_000, TimeFormat.mediaPosition(5_000, 1_000, 1f, false, 100_000, 9_000))
        assertEquals(13_000, TimeFormat.mediaPosition(5_000, 1_000, 1f, true, 100_000, 9_000))
        assertEquals(100_000, TimeFormat.mediaPosition(95_000, 1_000, 2f, true, 100_000, 21_000))
    }

    @Test fun saverDisablesOptionalWork() {
        val normal = PowerPolicy.compute(IslandSettings(), systemSaverOn = false)
        assertTrue(normal.animations && normal.tickMediaProgress && normal.loadArtwork)

        val manual = PowerPolicy.compute(IslandSettings(batterySaver = true), systemSaverOn = false)
        assertFalse(manual.animations || manual.tickMediaProgress || manual.loadArtwork)

        val follow = PowerPolicy.compute(IslandSettings(followSystemSaver = true), systemSaverOn = true)
        assertTrue(follow.saver)
        val ignore = PowerPolicy.compute(IslandSettings(followSystemSaver = false), systemSaverOn = true)
        assertFalse(ignore.saver)
    }
}
