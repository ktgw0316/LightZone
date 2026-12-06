package com.lightcrafts.ui.prefs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.dp
import com.lightcrafts.application.prefs.PreferencesMessage
import com.lightcrafts.application.prefs.PreferencesModel
import com.lightcrafts.application.prefs.PreferencesUpdate
import com.lightcrafts.application.prefs.SaveFormatPreferenceWorkflow
import com.lightcrafts.domain.prefs.SaveFormat
import com.lightcrafts.image.export.ImageExportOptions
import com.lightcrafts.ui.LightZoneTheme
import com.lightcrafts.ui.prefs.Locale.LOCALE
import com.lightcrafts.utils.Version
import java.awt.Component
import java.awt.Dialog
import java.awt.Window
import javax.swing.SwingUtilities
import javax.swing.WindowConstants

class PreferencesDialog private constructor() {
    companion object {
        @JvmStatic
        fun showDialog(
            parent: Component?,
            model: PreferencesModel,
            defaultExportOptions: ImageExportOptions,
            effectHandler: PreferencesEffectHandler,
            ui: PreferencesUi,
        ) {
            val owner = when (parent) {
                is Window -> parent
                null -> null
                else -> SwingUtilities.getWindowAncestor(parent)
            }
            val dialog = ComposeDialog(
                owner,
                Dialog.ModalityType.APPLICATION_MODAL,
                owner?.graphicsConfiguration,
            )
            dialog.title =
                "${Version.getApplicationName()} ${LOCALE.get("PreferencesDialogTitle")}"
            dialog.defaultCloseOperation = WindowConstants.DISPOSE_ON_CLOSE
            dialog.isResizable = false
            dialog.setContent {
                LightZoneTheme {
                    CompositionLocalProvider(
                        LocalMinimumInteractiveComponentSize provides 32.dp,
                    ) {
                        PreferencesDialogContent(
                            initialModel = model,
                            defaultExportOptions = defaultExportOptions,
                            effectHandler = effectHandler,
                            ui = ui,
                            onClose = dialog::dispose,
                        )
                    }
                }
            }
            dialog.pack()
            dialog.setLocationRelativeTo(parent)
            dialog.isVisible = true
        }
    }
}

@Composable
internal fun PreferencesDialogContent(
    initialModel: PreferencesModel,
    defaultExportOptions: ImageExportOptions,
    effectHandler: PreferencesEffectHandler,
    ui: PreferencesUi,
    onClose: () -> Unit,
) {
    val saveOptions = remember(defaultExportOptions) {
        SaveFormatPreferenceWorkflow.getExportOptions(defaultExportOptions)
    }
    var model by remember { mutableStateOf(initialModel) }
    var selectedExportOptions by remember {
        mutableStateOf(
            saveOptions
                .firstOrNull { formatFor(it) == model.saveFormat() }
                ?: throw IllegalStateException(
                    "No save options for selected format: ${model.saveFormat()}",
                ),
        )
    }
    var selectedTab by remember { mutableStateOf(0) }
    var generalHelp by remember { mutableStateOf("") }

    lateinit var dispatch: (PreferencesMessage) -> Unit
    dispatch = { message ->
        val transition = PreferencesUpdate.update(model, message)
        model = transition.model()
        transition.effects().forEach { effect ->
            effectHandler.handle(
                effect,
                selectedExportOptions,
                { nextMessage -> dispatch(nextMessage) },
                ui,
            )
        }
    }

    FlexBox(
        modifier = Modifier.width(760.dp)
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Escape &&
                    event.type == KeyEventType.KeyDown
                ) {
                    onClose()
                    true
                } else {
                    false
                }
            },
        config = {
            direction(FlexDirection.Column)
            alignItems(FlexAlignItems.Center)
            gap(8.dp)
        },
    ) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            listOf(
                LOCALE.get("GeneralPreferencesTab"),
                LOCALE.get("SavePreferencesTab"),
                LOCALE.get("CopyrightPreferencesTab"),
            ).forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = {
                        selectedTab = index
                        generalHelp = ""
                    },
                    text = { Text(title) },
                )
            }
        }
        when (selectedTab) {
            0 -> GeneralPreferencesPanel(
                model = model,
                dispatch = dispatch,
                helpText = generalHelp,
                onHelpChange = { generalHelp = it },
                modifier = Modifier.fillMaxWidth().flex { grow(1f) },
            )
            1 -> SavePreferencesPanel(
                selectedOptions = selectedExportOptions,
                availableOptions = saveOptions,
                onOptionsSelected = { options ->
                    selectedExportOptions = options
                    dispatch(PreferencesMessage.SaveFormatChanged(formatFor(options)))
                },
                modifier = Modifier.fillMaxWidth().flex { grow(1f) },
            )
            else -> CopyrightPreferencesPanel(
                settings = model.copyright(),
                dispatch = dispatch,
                modifier = Modifier.fillMaxWidth().flex { grow(1f) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                onClick = onClose,
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Text(LOCALE.get("PreferencesDialogCancelButton"))
            }
            TextButton(
                modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                onClick = {
                    onClose()
                    dispatch(PreferencesMessage.Apply())
                },
            ) {
                Text(LOCALE.get("PreferencesDialogOkButton"))
            }
        }
    }
}

private fun formatFor(options: ImageExportOptions): SaveFormat {
    return when (options.imageType) {
        com.lightcrafts.image.types.TIFFImageType.INSTANCE -> SaveFormat.TIFF
        com.lightcrafts.image.types.JPEGImageType.INSTANCE -> SaveFormat.JPEG
        else -> throw IllegalArgumentException(
            "Unsupported save image type: ${options.imageType.name}",
        )
    }
}
