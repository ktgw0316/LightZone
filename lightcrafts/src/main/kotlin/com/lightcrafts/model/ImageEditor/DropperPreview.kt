/* Copyright (C) 2005-2011 Fabio Riccardi */
/* Copyright (C) 2018-     Masahiro Kitagawa */

package com.lightcrafts.model.ImageEditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightcrafts.jai.JAIContext
import com.lightcrafts.jai.utils.Functions
import com.lightcrafts.model.ImageEditor.Locale.LOCALE
import com.lightcrafts.model.Preview
import com.lightcrafts.model.Region
import com.lightcrafts.ui.LightZoneTheme
import com.lightcrafts.utils.LCMS
import org.eclipse.imagen.IHSColorSpace
import java.awt.*
import java.lang.reflect.InvocationTargetException
import java.text.DecimalFormat
import androidx.compose.ui.graphics.Color as ComposeColor

private data class DropperPreviewState(
    val x: Int = 0,
    val y: Int = 0,
    val red: Int = 128,
    val green: Int = 128,
    val blue: Int = 128,
    val lightness: Int = 128,
    val zone: String = "0.0",
    val intensity: Int = 0,
    val hue: Int = 0,
    val saturation: Int = 0,
    val l: Int = 0,
    val a: Int = 0,
    val b: Int = 0,
    val swatch: ComposeColor = ComposeColor.Gray,
)

internal class DropperPreview(private val engine: ImageEditorEngine) : Preview() {
    private var location = Point(0, 0)
    private var color = Color.GRAY
    private var state by mutableStateOf(DropperPreviewState())

    private lateinit var composePanel: ComposePanel

    init {
        runOnEventDispatchThread(::initializeComposePanel)
    }

    private fun initializeComposePanel() {
        layout = BorderLayout()
        composePanel = ComposePanel().apply {
            preferredSize = Dimension(280, 190)
            setContent {
                DropperPreviewContent(state)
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

    override fun getName(): String = LOCALE.get("Sampler_Name")

    override fun setDropper(p: Point?) {
        if (p == null) {
            return
        }
        val sample = engine.getPixelValue(p.x, p.y)
        if (sample != null) {
            location = p
            color = sample
            state = calculateState(location, color)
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

    private fun calculateState(point: Point, awtColor: Color): DropperPreviewState {
        val red = awtColor.red
        val green = awtColor.green
        val blue = awtColor.blue
        val lightness = calcLightness(red, green, blue)
        val zone = calcZone(lightness.toDouble())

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
        val l = 100 * (0xffff and labColors[0].toInt()) / 0xffff
        val a = ((0xffff and labColors[1].toInt()) - 128 * 256) / 256
        val b = ((0xffff and labColors[2].toInt()) - 128 * 256) / 256

        val originalComponents = awtColor.getRGBComponents(null)
        val components = Functions.fromLinearToCS(
            JAIContext.systemColorSpace,
            originalComponents,
        )
        val hueDegrees = (ihsColor[1] / (2 * Math.PI)).toFloat()

        return DropperPreviewState(
            x = point.x,
            y = point.y,
            red = red,
            green = green,
            blue = blue,
            lightness = lightness.toInt(),
            zone = DecimalFormat("0.0").format(zone),
            intensity = (100 * ihsColor[0]).toInt(),
            hue = (360 * hueDegrees).toInt(),
            saturation = (100 * ihsColor[2]).toInt(),
            l = l,
            a = a,
            b = b,
            swatch = ComposeColor(
                red = components[0],
                green = components[1],
                blue = components[2],
                alpha = 1f,
            ),
        )
    }
}

@Composable
private fun DropperPreviewContent(state: DropperPreviewState) {
    LightZoneTheme {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ComposeColor.Gray)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        direction(FlexDirection.Row)
                        alignItems(FlexAlignItems.Center)
                        justifyContent(FlexJustifyContent.SpaceBetween)
                    },
                ) {
                    Column {
                        PreviewValue("x", state.x.toString())
                        PreviewValue("y", state.y.toString())
                    }
                    Column {
                        PreviewValue(LOCALE.get("Sampler_LuminosityLabel"), state.lightness.toString())
                        PreviewValue(LOCALE.get("Sampler_ZoneLabel"), state.zone)
                    }
                }
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        direction(FlexDirection.Row)
                        alignItems(FlexAlignItems.Center)
                        justifyContent(FlexJustifyContent.SpaceBetween)
                    },
                ) {
                    Column {
                        PreviewValue(LOCALE.get("Sampler_RedLabel"), state.red.toString())
                        PreviewValue(LOCALE.get("Sampler_GreenLabel"), state.green.toString())
                        PreviewValue(LOCALE.get("Sampler_BlueLabel"), state.blue.toString())
                    }
                    Column {
                        PreviewValue(LOCALE.get("Sampler_IntensityLabel"), "${state.intensity}%")
                        PreviewValue(LOCALE.get("Sampler_HueLabel"), "${state.hue}\u00B0")
                        PreviewValue(LOCALE.get("Sampler_SaturationLabel"), "${state.saturation}%")
                    }
                }
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        direction(FlexDirection.Row)
                        alignItems(FlexAlignItems.Center)
                        justifyContent(FlexJustifyContent.Start)
                    },
                ) {
                    Column {
                        PreviewValue("L", state.l.toString())
                        PreviewValue("a", state.a.toString())
                        PreviewValue("b", state.b.toString())
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .border(1.dp, ComposeColor.DarkGray)
                            .background(state.swatch),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewValue(name: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            color = ComposeColor.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            textAlign = TextAlign.End,
        )
        Text(
            text = ": $value",
            modifier = Modifier.width(74.dp),
            color = ComposeColor.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview
@Composable
private fun DropperPreviewContentPreview() {
    val state = DropperPreviewState(
        x = 100,
        y = 200,
        red = 255,
        green = 128,
        blue = 64,
        lightness = 128,
        zone = "5.0",
        intensity = 75,
        hue = 30,
        saturation = 80,
        l = 70,
        a = 20,
        b = 10,
        swatch = ComposeColor(1f, 0.5f, 0.25f, 1f),
    )
    DropperPreviewContent(state)
}
