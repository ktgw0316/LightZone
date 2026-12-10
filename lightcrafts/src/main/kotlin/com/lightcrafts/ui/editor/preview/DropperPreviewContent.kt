package com.lightcrafts.ui.editor.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lightcrafts.domain.editor.preview.DropperSample
import com.lightcrafts.ui.LightZoneTheme
import java.text.DecimalFormat

@Composable
internal fun DropperPreviewContent(
    sample: DropperSample?,
    labels: DropperPreviewLabels,
) {
    LightZoneTheme {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Gray)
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
                        PreviewValue("x", (sample?.x ?: 0).toString())
                        PreviewValue("y", (sample?.y ?: 0).toString())
                    }
                    Column {
                        PreviewValue(
                            labels.luminosity,
                            sample?.lightness?.toInt()?.toString() ?: "128",
                        )
                        PreviewValue(
                            labels.zone,
                            sample?.let { DecimalFormat("0.0").format(it.zone) } ?: "0.0",
                        )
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
                        PreviewValue(labels.red, (sample?.red ?: 128).toString())
                        PreviewValue(labels.green, (sample?.green ?: 128).toString())
                        PreviewValue(labels.blue, (sample?.blue ?: 128).toString())
                    }
                    Column {
                        PreviewValue(
                            labels.intensity,
                            "${sample?.let { (100 * it.intensity).toInt() } ?: 0}%",
                        )
                        PreviewValue(
                            labels.hue,
                            "${sample?.let {
                                (360 * (it.hueRadians / (2 * Math.PI)).toFloat()).toInt()
                            } ?: 0}\u00B0",
                        )
                        PreviewValue(
                            labels.saturation,
                            "${sample?.let { (100 * it.saturation).toInt() } ?: 0}%",
                        )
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
                        PreviewValue("L", (sample?.labL ?: 0).toString())
                        PreviewValue("a", (sample?.labA ?: 0).toString())
                        PreviewValue("b", (sample?.labB ?: 0).toString())
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .border(1.dp, Color.DarkGray)
                            .background(
                                sample?.let {
                                    Color(it.swatchRed, it.swatchGreen, it.swatchBlue)
                                } ?: Color.Gray,
                            ),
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
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            textAlign = TextAlign.End,
        )
        Text(
            text = ": $value",
            modifier = Modifier.width(74.dp),
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview
@Composable
private fun DropperPreviewContentPreview() {
    DropperPreviewContent(
        DropperSample(
            x = 100,
            y = 200,
            red = 255,
            green = 128,
            blue = 64,
            lightness = 128f,
            zone = 5.0,
            intensity = 0.75f,
            hueRadians = (Math.PI / 6).toFloat(),
            saturation = 0.8f,
            labL = 70,
            labA = 20,
            labB = 10,
            swatchRed = 1f,
            swatchGreen = 0.5f,
            swatchBlue = 0.25f,
        ),
        DropperPreviewLabels(
            luminosity = "Luminosity",
            zone = "Zone",
            red = "Red",
            green = "Green",
            blue = "Blue",
            intensity = "Intensity",
            hue = "Hue",
            saturation = "Saturation",
        ),
    )
}
