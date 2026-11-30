package com.lightcrafts.ui.prefs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.lightcrafts.application.prefs.PreferencesModel
import com.lightcrafts.application.prefs.SaveFormatPreferenceWorkflow
import com.lightcrafts.domain.prefs.InteractiveUpdateFrequency
import com.lightcrafts.domain.prefs.SaveFormat
import com.lightcrafts.image.types.JPEGImageType
import com.lightcrafts.ui.LightZoneTheme

private val model = PreferencesModel(
    "",
    listOf(""),
    PreferencesModel.GeneralSettings(
        512,
        8192,
        4096,
        InteractiveUpdateFrequency.NORMAL,
        System.getProperty("java.io.tmpdir") ?: "",
        true,
        "",
        false,
        false,
        true,
        true,
        false,
        false,
        true,
        false,
        true,
    ),
    SaveFormat.JPEG,
    PreferencesModel.CopyrightSettings(
        "(c) LightZone",
        "LightZone",
        "LightZone",
        "LightZone",
    ),
)

@Preview
@Composable
private fun GeneralPreferencesPanelPreview() {
    LightZoneTheme {
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides 32.dp,
        ) {
            Column(
                Modifier.width(760.dp)
                    .height(620.dp)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(12.dp),
            ) {
                GeneralPreferencesPanel(
                    model = model,
                    dispatch = {},
                    helpText = "",
                    onHelpChange = {},
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

@Preview
@Composable
private fun SavePreferencesPanelPreview() {
    val options = JPEGImageType.ExportOptions()
    LightZoneTheme {
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides 32.dp,
        ) {
            Column(
                Modifier.width(760.dp)
                    .height(620.dp)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(12.dp),
            ) {
                SavePreferencesPanel(
                    selectedOptions = options,
                    availableOptions =
                        SaveFormatPreferenceWorkflow.getExportOptions(options),
                    onOptionsSelected = {},
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

@Preview
@Composable
private fun CopyrightPreferencesPanelPreview() {
    LightZoneTheme {
        CompositionLocalProvider(
            LocalMinimumInteractiveComponentSize provides 32.dp,
        ) {
            Column(
                Modifier.width(760.dp)
                    .height(620.dp)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(12.dp),
            ) {
                CopyrightPreferencesPanel(
                    settings = model.copyright(),
                    dispatch = {},
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}
