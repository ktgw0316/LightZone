package com.lightcrafts.ui.prefs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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
