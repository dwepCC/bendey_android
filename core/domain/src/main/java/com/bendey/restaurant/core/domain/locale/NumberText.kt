package com.bendey.restaurant.core.domain.locale

import java.math.BigDecimal
import java.math.RoundingMode

/** Texto de los campos numéricos. El texto manda mientras se escribe: «1.» no puede volverse «1.0». */
object NumberText {
    private val decimal = Regex("""\d{0,9}(\.\d{0,6})?""")
    private val integer = Regex("""\d{0,9}""")

    /** Lo que queda escrito (la coma vale como punto), o null si esa tecla no corresponde. */
    fun accept(input: String, allowDecimals: Boolean = true): String? {
        val text = input.trim().replace(',', '.')
        return text.takeIf { (if (allowDecimals) decimal else integer).matches(it) }
    }

    /** null = vacío o sin dígitos todavía. */
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    fun format(value: Double, minDecimals: Int = 0): String {
        val number = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return number.setScale(maxOf(number.scale(), minDecimals, 0)).toPlainString()
    }
}
