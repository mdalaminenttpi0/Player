package com.example

import com.example.data.model.EqPresetsCatalog
import com.example.data.model.SampleCloudCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun eqCatalogHasAtLeast20PresetsAnd16BandsEach() {
        assertTrue(
            "Expected 20+ EQ presets, got ${EqPresetsCatalog.builtInPresets.size}",
            EqPresetsCatalog.builtInPresets.size >= 20
        )
        assertEquals(16, EqPresetsCatalog.bandLabels.size)
        assertEquals(16, EqPresetsCatalog.bandFrequenciesHz.size)
        EqPresetsCatalog.builtInPresets.forEach { preset ->
            assertEquals("Preset ${preset.name} must have 16 bands", 16, preset.bandsDb.size)
        }
    }

    @Test
    fun sampleCloudCatalogContains4kAndAudioStreams() {
        assertTrue(SampleCloudCatalog.defaultStreams.any { it.is4K })
        assertTrue(SampleCloudCatalog.defaultStreams.any { it.isDolbyAtmos })
    }
}
