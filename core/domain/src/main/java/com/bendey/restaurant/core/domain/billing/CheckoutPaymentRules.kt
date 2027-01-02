package com.bendey.restaurant.core.domain.billing

import com.bendey.restaurant.core.domain.locale.Money

private const val CENT = 0.009

fun paymentAmount(text: String): Double = text.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

sealed interface PaymentStatus {
    data object Exact : PaymentStatus
    data class Missing(val amount: Double) : PaymentStatus
    data class Change(val amount: Double) : PaymentStatus

    /** Varios métodos y alguno quedó sin monto. */
    data object EmptyLine : PaymentStatus

    /** Sobra dinero que no salió del efectivo: una tarjeta o un Yape no dan vuelto. */
    data object NoChangeWithoutCash : PaymentStatus

    val canCharge: Boolean get() = this is Exact || this is Change
}

fun paymentStatus(
    payments: List<CheckoutPaymentDraft>,
    payable: Double,
    isCash: (String) -> Boolean,
): PaymentStatus {
    val paid = payments.sumOf { paymentAmount(it.amount) }
    if (payments.isEmpty() || !paidCoversTotal(paid, payable)) {
        return PaymentStatus.Missing((payable - paid).coerceAtLeast(0.0))
    }
    if (payments.any { paymentAmount(it.amount) <= 0 }) return PaymentStatus.EmptyLine
    val change = paid - payable
    if (change <= CENT) return PaymentStatus.Exact
    val cash = payments.filter { isCash(it.method) }.sumOf { paymentAmount(it.amount) }
    return if (cash + CENT < change) PaymentStatus.NoChangeWithoutCash else PaymentStatus.Change(change)
}

/** Un solo método: paga el total. La referencia solo se conserva si el método no es efectivo. */
fun singlePayment(current: CheckoutPaymentDraft?, method: String, payable: Double, cash: Boolean): CheckoutPaymentDraft =
    CheckoutPaymentDraft(
        method = method,
        amount = Money.amount(payable),
        reference = if (cash || current?.method != method) "" else current.reference,
        cardType = current?.cardType.orEmpty(),
    )

/** Pasa a dos métodos: el cajero escribe cuánto va con el primero y el segundo toma el resto. */
fun splitPayments(current: CheckoutPaymentDraft, methodCodes: List<String>, payable: Double): List<CheckoutPaymentDraft> {
    val second = methodCodes.firstOrNull { it != current.method } ?: current.method
    return listOf(current.copy(amount = ""), CheckoutPaymentDraft(method = second, amount = Money.amount(payable)))
}

fun withSplitAmount(payments: List<CheckoutPaymentDraft>, index: Int, amount: String, payable: Double): List<CheckoutPaymentDraft> {
    val updated = payments.mapIndexed { i, p -> if (i == index) p.copy(amount = amount) else p }
    if (payments.size != 2 || index != 0) return updated
    val rest = payable - paymentAmount(amount)
    return listOf(updated[0], updated[1].copy(amount = if (rest > CENT) Money.amount(rest) else ""))
}
