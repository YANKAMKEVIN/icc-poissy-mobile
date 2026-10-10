package com.kevin.icc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kevin.icc.core.platform.isIOS
import com.kevin.icc.ui.theme.IccColors

/**
 * Platform-adaptive text field:
 *  - Android: Material 3 [OutlinedTextField] (floating label, outline).
 *  - iOS: a grouped-style rounded filled field with an inline placeholder (UIKit-like).
 */
@Composable
fun AdaptiveTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: String? = null
) {
    if (!isIOS) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = singleLine,
            shape = RoundedCornerShape(16.dp),
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            trailingIcon = trailingIcon,
            supportingText = supportingText?.let { { Text(it) } },
            modifier = modifier.fillMaxWidth()
        )
        return
    }

    val fieldBg = Color(0xFF767680).copy(alpha = 0.12f) // iOS tertiarySystemFill
    val borderColor = if (isError) Color(0xFFFF3B30) else Color.Transparent
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(fieldBg)
                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(IccColors.Blue),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = LocalTextStyle.current)
                    }
                    inner()
                }
            )
            if (trailingIcon != null) {
                Box(Modifier.padding(start = 8.dp)) { trailingIcon() }
            }
        }
        if (supportingText != null) {
            Text(
                supportingText,
                color = if (isError) Color(0xFFFF3B30) else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp)
            )
        }
    }
}
