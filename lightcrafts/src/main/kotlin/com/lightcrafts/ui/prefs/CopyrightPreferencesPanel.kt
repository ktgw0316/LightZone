package com.lightcrafts.ui.prefs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lightcrafts.application.prefs.PreferencesMessage
import com.lightcrafts.application.prefs.PreferencesModel
import com.lightcrafts.ui.components.CompactOutlinedTextField

import com.lightcrafts.ui.prefs.Locale.LOCALE

@Composable
internal fun CopyrightPreferencesPanel(
    settings: PreferencesModel.CopyrightSettings,
    dispatch: (PreferencesMessage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    LOCALE.get("CreatorLabel") + ':',
                    modifier = Modifier.width(110.dp).padding(end = 8.dp),
                )
                CompactOutlinedTextField(
                    value = settings.creatorText() ?: "",
                    onValueChange = {
                        dispatch(PreferencesMessage.CreatorChanged(it))
                    },
                    placeholder = {
                        settings.defaultCreator()?.let { Text(it) }
                            ?: Text(LOCALE.get("CreatorPlaceholderText"))
                    },
                    modifier = Modifier.width(250.dp),
                    singleLine = true,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    LOCALE.get("CopyrightLabel") + ':',
                    modifier = Modifier.width(110.dp).padding(top = 8.dp, end = 8.dp),
                )
                CompactOutlinedTextField(
                    value = settings.copyrightText() ?: "",
                    onValueChange = {
                        dispatch(PreferencesMessage.CopyrightChanged(it))
                    },
                    placeholder = {
                        settings.defaultCopyright()?.let { Text(it) }
                            ?: Text(LOCALE.get("CopyrightPlaceholderText"))
                    },
                    modifier = Modifier.width(250.dp).height(150.dp),
                    minLines = 5,
                    maxLines = 5,
                    compactHeight = false,
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                modifier = Modifier.heightIn(min = 32.dp, max = 36.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                onClick = {
                    dispatch(PreferencesMessage.RevertCopyrightDefaults())
                },
            ) {
                Text(LOCALE.get("CopyrightRevertButtonText"))
            }
        }
        HelpTextArea(LOCALE.get("CopyrightHelp"))
    }
}
