package com.lightcrafts.ui.editor.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lightcrafts.domain.editor.preview.DropperSample

internal data class DropperPreviewLabels(
    val luminosity: String,
    val zone: String,
    val red: String,
    val green: String,
    val blue: String,
    val intensity: String,
    val hue: String,
    val saturation: String,
)

internal class DropperPreviewView(
    private val labels: DropperPreviewLabels,
) {
    private var sample by mutableStateOf<DropperSample?>(null)

    fun show(sample: DropperSample) {
        this.sample = sample
    }

    @Composable
    fun Content() {
        DropperPreviewContent(sample, labels)
    }
}
