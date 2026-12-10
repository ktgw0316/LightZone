package com.lightcrafts.shell.editor.preview

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.ComposePanel
import com.lightcrafts.application.editor.preview.DropperColorAnalyzer
import com.lightcrafts.application.editor.preview.DropperPreviewWorkflow
import com.lightcrafts.domain.editor.preview.DropperColorAnalysis
import com.lightcrafts.image.color.ColorScience
import com.lightcrafts.jai.JAIContext
import com.lightcrafts.jai.utils.Functions
import com.lightcrafts.model.ImageEditor.DropperPreviewLocale
import com.lightcrafts.model.ImageEditor.ImageEditorEngine
import com.lightcrafts.model.Preview
import com.lightcrafts.model.Region
import com.lightcrafts.ui.editor.preview.DropperPreviewLabels
import com.lightcrafts.ui.editor.preview.DropperPreviewView
import com.lightcrafts.utils.LCMS
import org.eclipse.imagen.IHSColorSpace
import java.awt.*
import java.lang.reflect.InvocationTargetException

internal class DropperPreview(private val engine: ImageEditorEngine) : Preview() {
    private val view = DropperPreviewView(
        DropperPreviewLabels(
            luminosity = DropperPreviewLocale.get("Sampler_LuminosityLabel"),
            zone = DropperPreviewLocale.get("Sampler_ZoneLabel"),
            red = DropperPreviewLocale.get("Sampler_RedLabel"),
            green = DropperPreviewLocale.get("Sampler_GreenLabel"),
            blue = DropperPreviewLocale.get("Sampler_BlueLabel"),
            intensity = DropperPreviewLocale.get("Sampler_IntensityLabel"),
            hue = DropperPreviewLocale.get("Sampler_HueLabel"),
            saturation = DropperPreviewLocale.get("Sampler_SaturationLabel"),
        ),
    )
    private val workflow = DropperPreviewWorkflow(LegacyDropperColorAnalyzer())
    private lateinit var composePanel: ComposePanel

    init {
        runOnEventDispatchThread(::initializeComposePanel)
    }

    private fun initializeComposePanel() {
        layout = BorderLayout()
        composePanel = ComposePanel().apply {
            preferredSize = Dimension(280, 190)
            setContent {
                view.Content()
            }
        }
        addPreviewComponent(composePanel, BorderLayout.CENTER, -1)
    }

    private fun runOnEventDispatchThread(action: () -> Unit) {
        if (EventQueue.isDispatchThread()) {
            action()
            return
        }
        try {
            EventQueue.invokeAndWait(action)
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IllegalStateException("Interrupted while initializing the dropper preview", exception)
        } catch (exception: InvocationTargetException) {
            throw IllegalStateException(
                "Failed to initialize the dropper preview",
                exception.cause ?: exception,
            )
        }
    }

    override fun getName(): String = DropperPreviewLocale.get("Sampler_Name")

    override fun setDropper(p: Point?) {
        if (p == null) {
            return
        }
        val sample = engine.getPixelValue(p.x, p.y)
        if (sample != null) {
            view.show(workflow.sampleAt(p.x, p.y, sample.red, sample.green, sample.blue))
        }
        repaint()
    }

    override fun setRegion(region: Region?) = Unit

    override fun setSelected(selected: Boolean?) = Unit

    override fun addNotify() {
        super.addNotify()
        runOnEventDispatchThread {
            composePanel.isVisible = true
        }
    }

    @OptIn(ExperimentalComposeUiApi::class)
    override fun removeNotify() {
        runOnEventDispatchThread {
            composePanel.isVisible = false
        }
        super.removeNotify()
        runOnEventDispatchThread {
            composePanel.dispose()
        }
    }

    override fun addImpl(comp: Component, constraints: Any?, index: Int) {
        if (comp === composePanel) {
            addPreviewComponent(comp, constraints, index)
        } else {
            throw IllegalArgumentException("Preview JComponents can have no children")
        }
    }

    override fun paintComponent(graphics: Graphics) {
        // ComposePanel renders the preview content.
    }
}

private class LegacyDropperColorAnalyzer : DropperColorAnalyzer {
    override fun analyze(red: Int, green: Int, blue: Int): DropperColorAnalysis {
        val xyzColor = JAIContext.linearColorSpace.toCIEXYZ(
            floatArrayOf(red / 255f, green / 255f, blue / 255f),
        )
        val ihsColor = IHSColorSpace.getInstance().fromCIEXYZ(xyzColor)

        val labColors = shortArrayOf(0, 0, 0)
        val transform = LCMS.Transform(
            LCMS.Profile(JAIContext.linearProfile),
            LCMS.TYPE_RGB_16,
            LCMS.Profile(JAIContext.labProfile),
            LCMS.TYPE_Lab_16,
            LCMS.INTENT_RELATIVE_COLORIMETRIC,
            0,
        )
        transform.doTransform(
            shortArrayOf((red * 256).toShort(), (green * 256).toShort(), (blue * 256).toShort()),
            labColors,
        )
        val labL = 100 * (0xffff and labColors[0].toInt()) / 0xffff
        val labA = ((0xffff and labColors[1].toInt()) - 128 * 256) / 256
        val labB = ((0xffff and labColors[2].toInt()) - 128 * 256) / 256

        val originalComponents = Color(red, green, blue).getRGBComponents(null)
        val components = Functions.fromLinearToCS(
            JAIContext.systemColorSpace,
            originalComponents,
        )

        return DropperColorAnalysis(
            redWeight = ColorScience.Wr,
            greenWeight = ColorScience.Wg,
            blueWeight = ColorScience.Wb,
            intensity = ihsColor[0],
            hueRadians = ihsColor[1],
            saturation = ihsColor[2],
            labL = labL,
            labA = labA,
            labB = labB,
            swatchRed = components[0],
            swatchGreen = components[1],
            swatchBlue = components[2],
        )
    }
}