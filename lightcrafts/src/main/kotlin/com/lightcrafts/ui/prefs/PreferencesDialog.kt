package com.lightcrafts.ui.prefs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.background
import androidx.compose.ui.awt.ComposeDialog
import androidx.compose.ui.unit.dp
import com.lightcrafts.application.prefs.PreferencesMessage
import com.lightcrafts.application.prefs.PreferencesModel
import com.lightcrafts.application.prefs.SaveFormatPreferenceWorkflow
import com.lightcrafts.application.prefs.PreferencesUpdate
import com.lightcrafts.domain.prefs.SaveFormat
import com.lightcrafts.image.export.ImageExportOptions
import com.lightcrafts.utils.Version
import java.awt.Component
import java.awt.Dialog
import java.awt.Window
import javax.swing.SwingUtilities
import javax.swing.WindowConstants

import com.lightcrafts.ui.prefs.Locale.LOCALE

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
                PreferencesTheme {
                    CompositionLocalProvider(
                        LocalContentColor provides Color.White,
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
private fun PreferencesDialogContent(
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

    Column(
        modifier = Modifier.width(760.dp).height(620.dp)
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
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
        Spacer(Modifier.height(12.dp))
        when (selectedTab) {
            0 -> GeneralPreferencesPanel(
                model = model,
                dispatch = dispatch,
                helpText = generalHelp,
                onHelpChange = { generalHelp = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            1 -> SavePreferencesPanel(
                selectedOptions = selectedExportOptions,
                availableOptions = saveOptions,
                onOptionsSelected = { options ->
                    selectedExportOptions = options
                    dispatch(PreferencesMessage.SaveFormatChanged(formatFor(options)))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            else -> CopyrightPreferencesPanel(
                settings = model.copyright(),
                dispatch = dispatch,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onClose,
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Text(LOCALE.get("PreferencesDialogCancelButton"))
            }
            TextButton(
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
