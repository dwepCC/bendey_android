package com.bendey.restaurant.core.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.KeyboardType
import com.bendey.restaurant.core.domain.locale.NumberText

/** Precio o cantidad guardado como texto: teclado de números, y al salir completa los decimales. */
@Composable
fun BendeyDecimalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    minDecimals: Int = 2,
    placeholder: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    BendeyTextField(
        value = value,
        onValueChange = { input -> NumberText.accept(input)?.let(onValueChange) },
        label = label,
        placeholder = placeholder,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.onFocusChanged {
            if (focused && !it.isFocused) {
                NumberText.parse(value)?.let { number ->
                    val shown = NumberText.format(number, minDecimals)
                    if (shown != value) onValueChange(shown)
                }
            }
            focused = it.isFocused
        },
    )
}
