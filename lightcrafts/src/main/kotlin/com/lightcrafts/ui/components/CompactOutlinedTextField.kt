package com.lightcrafts.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompactOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    placeholder: @Composable (() -> Unit)? = null,
    compactHeight: Boolean = true,
) {
    val textFieldState = rememberTextFieldState(initialText = value)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    val interactionSource = remember { MutableInteractionSource() }
    val colors = OutlinedTextFieldDefaults.colors()
    val lineLimits = if (singleLine) {
        TextFieldLineLimits.SingleLine
    } else {
        TextFieldLineLimits.MultiLine(minLines, maxLines)
    }
    val textColor = when {
        isError -> MaterialTheme.colorScheme.error
        enabled -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }

    LaunchedEffect(value, textFieldState) {
        if (textFieldState.text != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text }
            .drop(1)
            .collect { currentOnValueChange.value(it.toString()) }
    }

    CompositionLocalProvider(
        LocalTextSelectionColors provides colors.textSelectionColors,
    ) {
        BasicTextField(
            state = textFieldState,
            modifier = modifier.then(
                if (compactHeight) Modifier.heightIn(min = 36.dp, max = 40.dp)
                else Modifier,
            ),
            enabled = enabled,
            readOnly = readOnly,
            textStyle = MaterialTheme.typography.bodyMedium.merge(
                TextStyle(color = textColor),
            ),
            cursorBrush = SolidColor(
                if (isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            ),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = KeyboardActionHandler { performDefaultAction ->
                val action = when (keyboardOptions.imeAction) {
                    ImeAction.Done -> keyboardActions.onDone
                    ImeAction.Go -> keyboardActions.onGo
                    ImeAction.Next -> keyboardActions.onNext
                    ImeAction.Previous -> keyboardActions.onPrevious
                    ImeAction.Search -> keyboardActions.onSearch
                    ImeAction.Send -> keyboardActions.onSend
                    else -> null
                }
                if (action == null) {
                    performDefaultAction()
                } else {
                    action.invoke(
                        object : KeyboardActionScope {
                            override fun defaultKeyboardAction(imeAction: ImeAction) {
                                if (imeAction == keyboardOptions.imeAction) {
                                    performDefaultAction()
                                }
                            }
                        },
                    )
                }
            },
            lineLimits = lineLimits,
            interactionSource = interactionSource,
            decorator = OutlinedTextFieldDefaults.decorator(
                state = textFieldState,
                enabled = enabled,
                lineLimits = lineLimits,
                outputTransformation = null,
                interactionSource = interactionSource,
                isError = isError,
                placeholder = placeholder,
                colors = colors,
                contentPadding = PaddingValues(
                    horizontal = 12.dp,
                    vertical = 8.dp,
                ),
                container = {
                    OutlinedTextFieldDefaults.Container(
                        enabled = enabled,
                        isError = isError,
                        interactionSource = interactionSource,
                        colors = colors,
                    )
                },
            ),
        )
    }
}
