package com.naryzach.ironlog.data

import androidx.compose.ui.graphics.Color
import com.naryzach.ironlog.data.settings.SettingsRepository
import com.naryzach.ironlog.ui.components.PlateStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PlateColorsTest {
    @Test fun `plate colours survive being stored and read back`() {
        val colors = mapOf(25.0 to 0xFFD32F2FL, 2.5 to 0xFF00897BL, 1.25 to 0xFF2B2F3AL)
        assertEquals(colors, SettingsRepository.decodePlateColors(SettingsRepository.encodePlateColors(colors)))
    }

    @Test fun `junk in the stored text is skipped rather than crashing`() {
        assertEquals(mapOf(20.0 to 0xFF1E5FBFL), SettingsRepository.decodePlateColors("20.0:${0xFF1E5FBFL};abc:1;;5.0:xyz;-3:7"))
        assertEquals(emptyMap<Double, Long>(), SettingsRepository.decodePlateColors(""))
    }

    @Test fun `a chosen colour replaces only that plate`() {
        val mine = mapOf(20.0 to 0xFF00897BL)
        assertEquals(Color(0xFF00897B), PlateStyle.color(20.0, WeightUnit.KG, mine))
        // everything else keeps the standard colour
        assertEquals(PlateStyle.standardColor(25.0, WeightUnit.KG), PlateStyle.color(25.0, WeightUnit.KG, mine))
        assertNotEquals(Color(0xFF00897B), PlateStyle.standardColor(20.0, WeightUnit.KG))
    }

    @Test fun `weights that differ only by rounding still find their colour`() {
        val mine = mapOf(2.5 to 0xFF7B1FA2L)
        assertEquals(Color(0xFF7B1FA2), PlateStyle.color(250 / 100.0, WeightUnit.LB, mine))
        assertEquals(Color(0xFF7B1FA2), PlateStyle.color(2.5000000001, WeightUnit.LB, mine))
    }
}
