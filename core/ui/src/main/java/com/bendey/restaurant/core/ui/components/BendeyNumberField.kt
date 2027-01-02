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

/**
 * Campo para un valor numérico. Guarda aparte el texto escrito: si se redibujara desde el número,
 * «1.» pasaría a «1.0» y lo siguiente caería en otro lugar (1.50 terminaba en 50).
 *
 * @param emptyValue valor mientras el campo está vacío.
 * @param blankWhenZero un cero se muestra vacío, para escribir sin borrar antes.
 */
@Composable
fun BendeyNumberField(
    value: Double,
    onValueChange: (Double) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    allowDecimals: Boolean = true,
    minDecimals: Int = 0,
    emptyValue: Double = 0.0,
    minValue: Double = 0.0,
    blankWhenZero: Boolean = false,
    placeholder: String? = null,
    fillWidth: Boolean = true,
) {
    val state = remember { NumberFieldState(value, allowDecimals, minDecimals, emptyValue, minValue, blankWhenZero) }
    state.sync(value)
    BendeyTextField(
        value = state.text,
        onValueChange = { input -> state.type(input)?.let(onValueChange) },
        label = label,
        placeholder = placeholder,
        fillWidth = fillWidth,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowDecimals) KeyboardType.Decimal else KeyboardType.Number,
        ),
        modifier = modifier.onFocusChanged { if (!it.isFocused) state.leave() },
    )
}

internal class NumberFieldState(
    initial: Double,
    private val allowDecimals: Boolean = true,
    private val minDecimals: Int = 0,
    private val emptyValue: Double = 0.0,
    private val minValue: Double = 0.0,
    private val blankWhenZero: Boolean = false,
) {
    var text by mutableStateOf(show(initial))
        private set
    private var seen = initial

    /** Enviados que aún no vuelven por el estado de la pantalla: llegan con retraso al teclear rápido. */
    private val sent = ArrayDeque<Double>()

    fun sync(value: Double) {
        if (value == seen) return
        seen = value
        val own = sent.indexOf(value)
        if (own >= 0) {
            repeat(own + 1) { sent.removeFirst() }
        } else {
            sent.clear()
            text = show(value)
        }
    }

    /** Valor nuevo, o null si la tecla no lo cambia. */
    fun type(input: String): Double? {
        val accepted = NumberText.accept(input, allowDecimals) ?: return null
        text = accepted
        val value = (NumberText.parse(accepted) ?: emptyValue).coerceAtLeast(minValue)
        if (value == (sent.lastOrNull() ?: seen)) return null
        sent.addLast(value)
        return value
    }

    fun leave() {
        val value = sent.lastOrNull() ?: seen
        text = show(value)
    }

    private fun show(value: Double): String =
        if (blankWhenZero && value == 0.0) "" else NumberText.format(value, minDecimals)
}
