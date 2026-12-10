package com.example.cellaliquot.data

import com.example.cellaliquot.calc.VolumeUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class PresetCodecTest {
    @Test fun `presets survive a round trip`() {
        val list = listOf(
            Preset("HEK293", "1", "6", "1", VolumeUnit.ML),
            Preset("Jurkat\tline", "5", "5", "500", VolumeUnit.UL)
        )
        val decoded = decodePresets(encodePresets(list))
        assertEquals(2, decoded.size)
        assertEquals(list[0], decoded[0])
        assertEquals("Jurkat line", decoded[1].name) // tabs are stripped
        assertEquals(VolumeUnit.UL, decoded[1].aliquotUnit)
    }

    @Test fun `bad lines are skipped`() {
        assertEquals(emptyList<Preset>(), decodePresets("nonsense\n\t\t"))
    }
}
