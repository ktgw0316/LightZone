package com.lightcrafts.ui.prefs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lightcrafts.application.prefs.PreferencesMessage
import com.lightcrafts.application.prefs.PreferencesModel
import com.lightcrafts.domain.prefs.InteractiveUpdateFrequency
import com.lightcrafts.ui.components.CompactOutlinedTextField
import com.lightcrafts.ui.prefs.Locale.LOCALE
import kotlin.math.roundToInt
import java.util.Locale as JavaLocale

@Composable
internal fun GeneralPreferencesPanel(
    model: PreferencesModel,
    dispatch: (PreferencesMessage) -> Unit,
    helpText: String,
    onHelpChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = model.general()
    Column(modifier) {
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(end = 8.dp),
        ) {
            val languageItems = remember(model.availableLanguages()) {
                model.availableLanguages()
                    .map { languageToItem(it) to it }
                    .distinctBy { it.first }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.first })
            }
            val selectedLanguage = languageItems
                .firstOrNull { it.second == model.language() }?.first
                ?: throw IllegalArgumentException(
                    "Unsupported language selection: ${model.language()}",
                )
            PreferenceRow(
                label = "Language",
                help = "Change the user interface language.",
                requiresRestart = true,
                onHelpChange = onHelpChange,
            ) {
                DropdownChoice(
                    selected = selectedLanguage,
                    choices = languageItems.map { it.first },
                ) { selected ->
                    val language = languageItems.first { it.first == selected }.second
                    dispatch(PreferencesMessage.LanguageChanged(language))
                }
            }

            val minimum = settings.minimumMemoryLimit()
            val maximum = settings.maximumMemoryLimit()
            PreferenceRow(
                label = LOCALE.get("HeapLimitItemLabel"),
                help = LOCALE.get("HeapLimitItemHelp"),
                requiresRestart = true,
                onHelpChange = onHelpChange,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (maximum > minimum) {
                        Slider(
                            value = settings.memoryLimit().toFloat(),
                            onValueChange = {
                                dispatch(
                                    PreferencesMessage.MemoryLimitChanged(
                                        it.roundToInt(),
                                    ),
                                )
                            },
                            valueRange = minimum.toFloat()..maximum.toFloat(),
                            steps = (maximum - minimum - 1).coerceAtLeast(0),
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Slider(
                            value = 500f,
                            onValueChange = {},
                            valueRange = 0f..1000f,
                            enabled = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        "${if (maximum > minimum) settings.memoryLimit() else maximum} MB",
                        modifier = Modifier.width(72.dp),
                        textAlign = TextAlign.End,
                    )
                }
            }

            val frequencies = listOf(
                InteractiveUpdateFrequency.FREQUENT to
                    LOCALE.get("UpdateFrequentLabel"),
                InteractiveUpdateFrequency.NORMAL to
                    LOCALE.get("UpdateNormalLabel"),
                InteractiveUpdateFrequency.INFREQUENT to
                    LOCALE.get("UpdateInfrequentLabel"),
            )
            PreferenceRow(
                label = LOCALE.get("UpdateInteractiveLabel"),
                help = LOCALE.get("UpdateInteractiveHelp"),
                requiresRestart = false,
                onHelpChange = onHelpChange,
            ) {
                val selected = frequencies.first {
                    it.first == settings.interactiveUpdateFrequency()
                }
                DropdownChoice(
                    selected = selected.second,
                    choices = frequencies.map { it.second },
                ) { label ->
                    dispatch(
                        PreferencesMessage.InteractiveUpdateChanged(
                            frequencies.first { it.second == label }.first,
                        ),
                    )
                }
            }

            PreferenceRow(
                label = LOCALE.get("ScratchFileItemLabel"),
                help = LOCALE.get("ScratchFileItemHelp"),
                requiresRestart = true,
                onHelpChange = onHelpChange,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CompactOutlinedTextField(
                        value = settings.scratchDirectory(),
                        onValueChange = {},
                        readOnly = true,
                        enabled = settings.scratchDirectoryEnabled(),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    PreferenceTooltip(LOCALE.get("ScratchFileItemToolTip")) {
                        Button(
                            modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
                            contentPadding = PaddingValues(
                                horizontal = 12.dp,
                                vertical = 4.dp,
                            ),
                            onClick = {
                                dispatch(PreferencesMessage.ChooseScratchDirectory())
                            },
                        ) {
                            Text(LOCALE.get("ScratchFileItemButton"))
                        }
                    }
                }
            }

            if (settings.displayProfileAvailable()) {
                PreferenceRow(
                    label = LOCALE.get("DisplayProfileItemLabel"),
                    help = LOCALE.get("DisplayProfileItemHelp"),
                    requiresRestart = true,
                    onHelpChange = onHelpChange,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompactOutlinedTextField(
                            value = settings.displayProfilePath(),
                            onValueChange = {},
                            readOnly = true,
                            enabled = settings.displayProfileEnabled(),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        PreferenceTooltip(
                            LOCALE.get("DisplayProfileItemToolTip"),
                        ) {
                            Button(
                                modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
                                contentPadding = PaddingValues(
                                    horizontal = 12.dp,
                                    vertical = 4.dp,
                                ),
                                onClick = {
                                    dispatch(
                                        PreferencesMessage.ChooseDisplayProfile(),
                                    )
                                },
                            ) {
                                Text(LOCALE.get("DisplayProfileItemButton"))
                            }
                        }
                    }
                }
            }

            PreferenceRow(
                label = LOCALE.get("BrowserCacheItemLabel"),
                help = LOCALE.get("BrowserCacheItemHelp"),
                requiresRestart = false,
                onHelpChange = onHelpChange,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RadioChoice(
                        text = LOCALE.get("BrowserCacheItemLocalOption"),
                        selected = settings.localBrowserCache(),
                    ) {
                        dispatch(PreferencesMessage.BrowserCacheScopeChanged(true))
                    }
                    RadioChoice(
                        text = LOCALE.get("BrowserCacheItemGlobalOption"),
                        selected = !settings.localBrowserCache(),
                    ) {
                        dispatch(PreferencesMessage.BrowserCacheScopeChanged(false))
                    }
                    Spacer(Modifier.weight(1f))
                    PreferenceTooltip(
                        LOCALE.get("BrowserCacheItemClearToolTip"),
                    ) {
                        Button(
                            modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
                            contentPadding = PaddingValues(
                                horizontal = 12.dp,
                                vertical = 4.dp,
                            ),
                            onClick = {
                                dispatch(PreferencesMessage.ClearBrowserCache())
                            },
                        ) {
                            Text(LOCALE.get("BrowserCacheItemClearButton"))
                        }
                    }
                }
            }

            PreferenceRow(
                label = LOCALE.get("CheckForUpdateItemLabel"),
                help = LOCALE.get("CheckForUpdateItemHelp"),
                requiresRestart = false,
                onHelpChange = onHelpChange,
            ) {
                CheckboxChoice(
                    checked = settings.checkForUpdate(),
                    onCheckedChange = {
                        dispatch(PreferencesMessage.CheckForUpdateChanged(it))
                    },
                )
            }

            DirectoryPreference(
                labelKey = "ExportDirectoryItemLabel",
                helpKey = "ExportDirectoryItemHelp",
                originalKey = "ExportDirectoryOriginalButton",
                recentKey = "ExportDirectoryRecentButton",
                selectedOriginal = settings.exportByOriginal(),
                onHelpChange = onHelpChange,
            ) {
                dispatch(PreferencesMessage.ExportDirectoryModeChanged(it))
            }

            DirectoryPreference(
                labelKey = "SaveDirectoryItemLabel",
                helpKey = "SaveDirectoryItemHelp",
                originalKey = "SaveDirectoryOriginalButton",
                recentKey = "SaveDirectoryRecentButton",
                selectedOriginal = settings.saveByOriginal(),
                onHelpChange = onHelpChange,
            ) {
                dispatch(PreferencesMessage.SaveDirectoryModeChanged(it))
            }

            PreferenceRow(
                label = LOCALE.get("AutoSaveItemLabel"),
                help = LOCALE.get("AutoSaveItemHelp"),
                requiresRestart = false,
                onHelpChange = onHelpChange,
            ) {
                CheckboxChoice(
                    checked = settings.autoSave(),
                    onCheckedChange = {
                        dispatch(PreferencesMessage.AutoSaveChanged(it))
                    },
                )
            }

            PreferenceRow(
                label = LOCALE.get("IntegrationLabel"),
                help = LOCALE.get("IntegrationHelp"),
                requiresRestart = false,
                onHelpChange = onHelpChange,
            ) {
                CheckboxChoice(
                    checked = settings.integrationEnabled(),
                    onCheckedChange = {
                        dispatch(PreferencesMessage.IntegrationChanged(it))
                    },
                )
            }

            PreferenceRow(
                label = LOCALE.get("ShowToolTitlesItemLabel"),
                help = LOCALE.get("ShowToolTitlesItemHelp"),
                requiresRestart = false,
                onHelpChange = onHelpChange,
            ) {
                CheckboxChoice(
                    checked = settings.showToolTitles(),
                    onCheckedChange = {
                        dispatch(PreferencesMessage.ToolTitlesChanged(it))
                    },
                )
            }

            PreferenceRow(
                label = LOCALE.get("ClearPrefsItemLabel"),
                help = LOCALE.get("ClearPrefsItemHelp"),
                requiresRestart = false,
                onHelpChange = onHelpChange,
            ) {
                Button(
                    modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
                    contentPadding = PaddingValues(
                        horizontal = 12.dp,
                        vertical = 4.dp,
                    ),
                    onClick = {
                        dispatch(PreferencesMessage.ClearPreferences())
                    },
                ) {
                    Text(LOCALE.get("ClearPrefsItemButton"))
                }
            }
        }
        HelpTextArea(helpText)
    }
}

@Composable
private fun DirectoryPreference(
    labelKey: String,
    helpKey: String,
    originalKey: String,
    recentKey: String,
    selectedOriginal: Boolean,
    onHelpChange: (String) -> Unit,
    onSelectionChanged: (Boolean) -> Unit,
) {
    PreferenceRow(
        label = LOCALE.get(labelKey),
        help = LOCALE.get(helpKey),
        requiresRestart = false,
        onHelpChange = onHelpChange,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioChoice(
                text = LOCALE.get(originalKey),
                selected = selectedOriginal,
            ) {
                onSelectionChanged(true)
            }
            RadioChoice(
                text = LOCALE.get(recentKey),
                selected = !selectedOriginal,
            ) {
                onSelectionChanged(false)
            }
        }
    }
}

@Composable
private fun PreferenceRow(
    label: String,
    help: String,
    requiresRestart: Boolean,
    onHelpChange: (String) -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(hovered) {
        onHelpChange(
            if (hovered) {
                help + if (requiresRestart) {
                    "  " + LOCALE.get("PreferencesRestartMessage")
                } else {
                    ""
                }
            } else {
                ""
            },
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 32.dp)
            .hoverable(interactionSource)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.width(220.dp).padding(end = 8.dp))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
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
            modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
            contentPadding = PaddingValues(
                horizontal = 12.dp,
                vertical = 4.dp,
            ),
            onClick = { expanded = true },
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

@Composable
private fun RadioChoice(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            text,
            modifier = Modifier.clickable(onClick = onClick).padding(end = 6.dp),
        )
    }
}

@Composable
private fun CheckboxChoice(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Checkbox(checked = checked, onCheckedChange = onCheckedChange)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreferenceTooltip(
    text: String,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Above,
        ),
        tooltip = { PlainTooltip { Text(text) } },
        state = rememberTooltipState(),
        content = content,
    )
}

@Composable
internal fun HelpTextArea(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .height(70.dp)
            .border(BorderStroke(1.dp, Color.Gray))
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text(text)
    }
}

private fun languageToItem(language: String): String {
    val normalized = language.trim()
    if (normalized.isEmpty()) return "(System Default)"
    val locale = JavaLocale(normalized)
    return locale.getDisplayLanguage(locale)
}
