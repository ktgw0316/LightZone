package com.lightcrafts.domain.editor.preview

import kotlin.math.ln
import kotlin.math.ln1p

data class DropperColorAnalysis(
    val redWeight: Float,
    val greenWeight: Float,
    val blueWeight: Float,
    val intensity: Float,
    val hueRadians: Float,
    val saturation: Float,
    val labL: Int,
    val labA: Int,
    val labB: Int,
    val swatchRed: Float,
    val swatchGreen: Float,
    val swatchBlue: Float,
)

data class DropperSample(
    val x: Int,
    val y: Int,
    val red: Int,
    val green: Int,
    val blue: Int,
    val lightness: Float,
    val zone: Double,
    val intensity: Float,
    val hueRadians: Float,
    val saturation: Float,
    val labL: Int,
    val labA: Int,
    val labB: Int,
    val swatchRed: Float,
    val swatchGreen: Float,
    val swatchBlue: Float,
) {
    companion object {
        fun create(
            x: Int,
            y: Int,
            red: Int,
            green: Int,
            blue: Int,
            analysis: DropperColorAnalysis,
        ): DropperSample {
            val lightness =
                analysis.redWeight * red +
                    analysis.greenWeight * green +
                    analysis.blueWeight * blue
            val zone = 16.0 * ln1p(lightness.toDouble()) / (8.0 * ln(2.0))

            return DropperSample(
                x = x,
                y = y,
                red = red,
                green = green,
                blue = blue,
                lightness = lightness,
                zone = zone,
                intensity = analysis.intensity,
                hueRadians = analysis.hueRadians,
                saturation = analysis.saturation,
                labL = analysis.labL,
                labA = analysis.labA,
                labB = analysis.labB,
                swatchRed = analysis.swatchRed,
                swatchGreen = analysis.swatchGreen,
                swatchBlue = analysis.swatchBlue,
            )
        }
    }
}
