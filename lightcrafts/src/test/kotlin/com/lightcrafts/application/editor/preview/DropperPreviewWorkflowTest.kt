package com.lightcrafts.application.editor.preview

import com.lightcrafts.domain.editor.preview.DropperColorAnalysis
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DropperPreviewWorkflowTest {
    @Test
    fun sampleAtCombinesPixelLocationAndColorAnalysis() {
        val workflow = DropperPreviewWorkflow { red, green, blue ->
            assertEquals(20, red)
            assertEquals(40, green)
            assertEquals(60, blue)
            DropperColorAnalysis(
                redWeight = 0.25f,
                greenWeight = 0.5f,
                blueWeight = 0.25f,
                intensity = 0.7f,
                hueRadians = 1.2f,
                saturation = 0.8f,
                labL = 30,
                labA = 5,
                labB = -4,
                swatchRed = 0.1f,
                swatchGreen = 0.2f,
                swatchBlue = 0.3f,
            )
        }

        val sample = workflow.sampleAt(12, 34, 20, 40, 60)

        assertEquals(12, sample.x)
        assertEquals(34, sample.y)
        assertEquals(20, sample.red)
        assertEquals(40, sample.green)
        assertEquals(60, sample.blue)
        assertEquals(40f, sample.lightness)
        assertEquals(16.0 * kotlin.math.ln1p(40.0) / (8.0 * kotlin.math.ln(2.0)), sample.zone)
        assertEquals(0.7f, sample.intensity)
        assertEquals(1.2f, sample.hueRadians)
        assertEquals(0.8f, sample.saturation)
        assertEquals(30, sample.labL)
        assertEquals(5, sample.labA)
        assertEquals(-4, sample.labB)
        assertEquals(0.1f, sample.swatchRed)
        assertEquals(0.2f, sample.swatchGreen)
        assertEquals(0.3f, sample.swatchBlue)
    }
}
