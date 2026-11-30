package com.lightcrafts.ui.prefs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lightcrafts.image.color.ColorProfileInfo
import com.lightcrafts.image.export.ImageExportOptions
import com.lightcrafts.image.export.ImageFileExportOptions
import com.lightcrafts.image.types.JPEGImageType
import com.lightcrafts.image.types.TIFFImageType
import com.lightcrafts.model.RenderingIntent
import com.lightcrafts.platform.Platform
import com.lightcrafts.ui.export.ExportLogic
import com.lightcrafts.ui.export.Locale.LOCALE as EXPORT_LOCALE
import java.awt.color.ICC_Profile

import com.lightcrafts.ui.prefs.Locale.LOCALE

@Composable
internal fun SavePreferencesPanel(
    selectedOptions: ImageExportOptions,
    availableOptions: List<ImageExportOptions>,
    onOptionsSelected: (ImageExportOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = remember {
        listOf(
            EXPORT_LOCALE.get("FitWithin1024") to 1024,
            EXPORT_LOCALE.get("FitWithin1536") to 1536,
            EXPORT_LOCALE.get("FitWithin2048") to 2048,
            EXPORT_LOCALE.get("FitWithin2560") to 2560,
            EXPORT_LOCALE.get("DontLimit") to 0,
        )
    }
    Column(modifier) {
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(end = 8.dp),
        ) {
            ExportOptionRow(LOCALE.get("SaveTypeLabel")) {
                DropdownChoice(
                    selected = selectedOptions.imageType.name,
                    choices = availableOptions.map { it.imageType.name },
                ) { selected ->
                    val nextOptions =
                        availableOptions.first { it.imageType.name == selected }
                    ExportLogic.mergeExportOptions(selectedOptions, nextOptions)
                    onOptionsSelected(nextOptions)
                }
            }
            val fileOptions = selectedOptions as? ImageFileExportOptions
            if (fileOptions != null) {
                ColorProfileChoice(fileOptions)
                ExportOptionRow(EXPORT_LOCALE.get("ResizeToLabel")) {
                val defaultSize = sizes.firstOrNull {
                        it.second == fileOptions.resizeWidth.value
                    }?.first ?: sizes.first().first
                var selectedSize by remember(fileOptions) {
                    mutableStateOf(defaultSize)
                }
                DropdownChoice(
                    selected = selectedSize,
                    choices = sizes.map { it.first },
                ) { label ->
                    val size = sizes.first { it.first == label }.second
                    fileOptions.resizeWidth.setValue(size)
                    fileOptions.resizeHeight.setValue(size)
                    selectedSize = label
                    }
                }
                RenderingIntentChoice(fileOptions)
                when (selectedOptions) {
                    is JPEGImageType.ExportOptions -> QualityControl(selectedOptions)
                    is TIFFImageType.ExportOptions -> {
                        CompressionControl(selectedOptions)
                        BitDepthChoice(selectedOptions)
                    }
                }
                ResolutionControl(fileOptions)
            }
        }
        HelpTextArea(LOCALE.get("SaveHelp"))
    }
}

@Composable
private fun ColorProfileChoice(options: ImageFileExportOptions) {
    val profileNames = remember {
        ColorProfileInfo.arrangeForMenu(Platform.getPlatform().exportProfiles)
            .map { it?.name }
    }
    var currentName by remember(options) {
        mutableStateOf(options.colorProfile.value.orEmpty())
    }
    val choices = remember(profileNames, currentName) {
        if (profileNames.filterNotNull().contains(currentName)) {
            profileNames
        } else {
            profileNames + currentName
        }
    }
    var expanded by remember { mutableStateOf(false) }
    ExportOptionRow(EXPORT_LOCALE.get("ColorProfileLabel")) {
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Text(currentName)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                choices.forEach { name ->
                    if (name == null) {
                        HorizontalDivider()
                    } else {
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                expanded = false
                                options.colorProfile.setValue(name)
                                currentName = name
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderingIntentChoice(options: ImageFileExportOptions) {
    val intents = remember { RenderingIntent.getAll().toList() }
    var current by remember(options) {
        mutableStateOf(
            renderingIntentFor(
                options.renderingIntent.value,
                options.blackPointCompensation.value,
            ),
        )
    }
    ExportOptionRow(EXPORT_LOCALE.get("RenderingIntentLabel")) {
        DropdownChoice(
            selected = current.toString(),
            choices = intents.map { it.toString() },
        ) { selected ->
            val intent = intents.first { it.toString() == selected }
            options.renderingIntent.setValue(renderingIntentCode(intent))
            options.blackPointCompensation.setValue(
                intent == RenderingIntent.RELATIVE_COLORIMETRIC_BP,
            )
            current = intent
        }
    }
}

@Composable
private fun QualityControl(options: JPEGImageType.ExportOptions) {
    var quality by remember(options) {
        mutableStateOf(options.quality.value)
    }
    ExportOptionRow(EXPORT_LOCALE.get("QualityLabel")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = quality.coerceIn(0, 100).toFloat(),
                onValueChange = {
                    quality = it.toInt()
                    options.quality.setValue(quality)
                },
                valueRange = 0f..100f,
                steps = 99,
                modifier = Modifier.weight(1f),
            )
            Text(
                quality.toString(),
                modifier = Modifier.width(40.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun CompressionControl(options: TIFFImageType.ExportOptions) {
    var enabled by remember(options) {
        mutableStateOf(options.lzwCompression.value)
    }
    ExportOptionRow(EXPORT_LOCALE.get("CompressionLabel")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = enabled,
                onCheckedChange = {
                    enabled = it
                    options.lzwCompression.setValue(it)
                },
            )
            Text("LZW")
        }
    }
}

@Composable
private fun BitDepthChoice(options: TIFFImageType.ExportOptions) {
    val labels = listOf(
        EXPORT_LOCALE.get("BitsPixel8") to 8,
        EXPORT_LOCALE.get("BitsPixel16") to 16,
    )
    var selected by remember(options) {
        mutableStateOf(
            labels.first { it.second == options.bitsPerChannel.value }.first,
        )
    }
    ExportOptionRow(EXPORT_LOCALE.get("BitDepthLabel")) {
        DropdownChoice(
            selected = selected,
            choices = labels.map { it.first },
        ) { label ->
            options.bitsPerChannel.setValue(
                labels.first { it.first == label }.second,
            )
            selected = label
        }
    }
}

@Composable
private fun ResolutionControl(options: ImageFileExportOptions) {
    var text by remember(options) {
        mutableStateOf(options.resolution.value.toString())
    }
    ExportOptionRow("Pixels per inch") {
        OutlinedTextField(
            value = text,
            onValueChange = { value ->
                text = value
                value.toIntOrNull()?.takeIf { it > 0 }?.let {
                    options.resolution.setValue(it)
                }
            },
            modifier = Modifier.width(112.dp).onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown ||
                    (event.key != Key.DirectionUp && event.key != Key.DirectionDown)
                ) {
                    false
                } else {
                    val current = text.toIntOrNull()
                    if (current == null || current <= 0) {
                        false
                    } else {
                        val next = when (event.key) {
                            Key.DirectionUp -> current + 1
                            else -> (current - 1).coerceAtLeast(1)
                        }
                        text = next.toString()
                        options.resolution.setValue(next)
                        true
                    }
                }
            },
            singleLine = true,
            isError = text.toIntOrNull()?.let { it <= 0 } ?: true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

@Composable
private fun ExportOptionRow(
    label: String,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.width(190.dp).padding(end = 8.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            content = content,
        )
    }
}

@Composable
private fun DropdownChoice(
    selected: String,
    choices: List<String>,
    modifier: Modifier = Modifier,
    onSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Text(selected)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice) },
                    onClick = {
                        expanded = false
                        onSelected(choice)
                    },
                )
            }
        }
    }
}

private fun renderingIntentFor(code: Int, bpc: Boolean): RenderingIntent {
    return when (code) {
        ICC_Profile.icAbsoluteColorimetric ->
            RenderingIntent.ABSOLUTE_COLORIMETRIC
        ICC_Profile.icPerceptual -> RenderingIntent.PERCEPTUAL
        ICC_Profile.icRelativeColorimetric ->
            if (bpc) RenderingIntent.RELATIVE_COLORIMETRIC_BP
            else RenderingIntent.RELATIVE_COLORIMETRIC
        ICC_Profile.icSaturation -> RenderingIntent.SATURATION
        else -> RenderingIntent.PERCEPTUAL
    }
}

private fun renderingIntentCode(intent: RenderingIntent): Int {
    return when (intent) {
        RenderingIntent.ABSOLUTE_COLORIMETRIC ->
            ICC_Profile.icAbsoluteColorimetric
        RenderingIntent.PERCEPTUAL -> ICC_Profile.icPerceptual
        RenderingIntent.RELATIVE_COLORIMETRIC,
        RenderingIntent.RELATIVE_COLORIMETRIC_BP ->
            ICC_Profile.icRelativeColorimetric
        RenderingIntent.SATURATION -> ICC_Profile.icSaturation
        else -> ICC_Profile.icPerceptual
    }
}
