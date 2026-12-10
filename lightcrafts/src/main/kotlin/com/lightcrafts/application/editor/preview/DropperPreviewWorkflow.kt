package com.lightcrafts.application.editor.preview

import com.lightcrafts.domain.editor.preview.DropperColorAnalysis
import com.lightcrafts.domain.editor.preview.DropperSample

fun interface DropperColorAnalyzer {
    fun analyze(red: Int, green: Int, blue: Int): DropperColorAnalysis
}

class DropperPreviewWorkflow(
    private val colorAnalyzer: DropperColorAnalyzer,
) {
    fun sampleAt(x: Int, y: Int, red: Int, green: Int, blue: Int): DropperSample {
        val analysis = colorAnalyzer.analyze(red, green, blue)
        return DropperSample.create(x, y, red, green, blue, analysis)
    }
}
