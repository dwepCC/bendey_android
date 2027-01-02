package com.bendey.restaurant.core.ui.checkout

import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.billing.CheckoutPaymentDraft
import com.bendey.restaurant.core.domain.billing.PaymentMethodOption
import com.bendey.restaurant.core.domain.billing.paymentAmount
import com.bendey.restaurant.core.domain.billing.singlePayment
import com.bendey.restaurant.core.domain.billing.withSplitAmount
import com.bendey.restaurant.core.domain.locale.Money
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import com.bendey.restaurant.core.ui.components.BendeyCompactIconButton
import com.bendey.restaurant.core.ui.components.BendeyDecimalTextField
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField

private const val METHODS_PER_ROW = 5
private const val MAX_METHODS_SHOWN = METHODS_PER_ROW * 2

/** «¿Cómo paga?»: un toque por método. */
@Composable
internal fun CheckoutPaymentSection(
    methods: List<PaymentMethodOption>,
    payments: List<CheckoutPaymentDraft>,
    payable: Double,
    isCash: (String) -> Boolean,
    onPaymentsChange: (List<CheckoutPaymentDraft>) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        // La indicación va aquí y no junto al botón: con el teclado abierto taparía la segunda línea.
        CheckoutLabel(
            when {
                payments.size < 2 || payments.none { paymentAmount(it.amount) <= 0 } -> "¿Cómo paga?"
                payments.size == 2 -> "Escribe un monto: el otro se completa solo"
                else -> "Escribe cuánto paga con cada método"
            },
        )
        if (payments.size > 1) {
            SplitPayments(methods, payments, payable, isCash, onPaymentsChange)
        } else {
            SinglePayment(methods, payments.firstOrNull(), payable, isCash) { onPaymentsChange(listOf(it)) }
        }
    }
}

@Composable
private fun SinglePayment(
    methods: List<PaymentMethodOption>,
    payment: CheckoutPaymentDraft?,
    payable: Double,
    isCash: (String) -> Boolean,
    onChange: (CheckoutPaymentDraft) -> Unit,
) {
    var showAll by remember { mutableStateOf(false) }
    val ordered = remember(methods) { paymentMethodsInOrder(methods) }
    val selectedIndex = ordered.indexOfFirst { it.code == payment?.method }
    val collapsed = !showAll && ordered.size > MAX_METHODS_SHOWN && selectedIndex < MAX_METHODS_SHOWN - 1
    val shown = if (collapsed) ordered.take(MAX_METHODS_SHOWN - 1) else ordered
    CheckoutChoiceGrid(
        columns = ordered.size.coerceAtMost(METHODS_PER_ROW),
        choices = shown.map { method ->
            CheckoutChoice(
                paymentMethodShortName(method.name),
                selected = method.code == payment?.method,
                look = PaymentMethodLook.of(method),
            ) {
                if (method.code != payment?.method) onChange(singlePayment(payment, method.code, payable, method.isCash))
            }
        } + if (collapsed) listOf(CheckoutChoice("Más", selected = false, look = PaymentMethodLook.More) { showAll = true }) else emptyList(),
    )
    if (payment == null) return
    if (isCash(payment.method)) {
        CashReceived(payment, payable, onChange)
    } else {
        CardTypeChoice(payment, onChange)
        ReferenceField(payment, onChange)
    }
}

/** Opcional: vacío es pago exacto. Solo se escribe cuando el cliente da de más y hay que calcular el vuelto. */
@Composable
private fun CashReceived(payment: CheckoutPaymentDraft, payable: Double, onChange: (CheckoutPaymentDraft) -> Unit) {
    var received by remember { mutableStateOf("") }
    // Un descuento cambia el total y reinicia el monto: lo que ya se escribió sigue mandando.
    LaunchedEffect(payable) { if (received.isNotBlank()) onChange(payment.copy(amount = received)) }
    BendeyDecimalTextField(
        value = received,
        onValueChange = {
            received = it
            onChange(payment.copy(amount = it.ifBlank { Money.amount(payable) }))
        },
        label = "Efectivo recibido (opcional)",
        placeholder = Money.format(payable),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SplitPayments(
    methods: List<PaymentMethodOption>,
    payments: List<CheckoutPaymentDraft>,
    payable: Double,
    isCash: (String) -> Boolean,
    onPaymentsChange: (List<CheckoutPaymentDraft>) -> Unit,
) {
    // Al dividir, lo único que falta es cuánto va con el primero: el cursor ya queda ahí.
    val firstAmount = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (payments.first().amount.isBlank()) firstAmount.requestFocus() }
    payments.forEachIndexed { index, line ->
        fun update(changed: CheckoutPaymentDraft) =
            onPaymentsChange(payments.mapIndexed { i, p -> if (i == index) changed else p })
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
            verticalAlignment = Alignment.Bottom,
        ) {
            MethodPicker(
                methods = methods,
                selected = line.method,
                onSelect = { update(line.copy(method = it, reference = "")) },
                modifier = Modifier.weight(1f),
            )
            BendeyDecimalTextField(
                value = line.amount,
                onValueChange = { onPaymentsChange(withSplitAmount(payments, index, it, payable)) },
                label = "Monto (${Money.symbol})",
                modifier = Modifier
                    .weight(1f)
                    .then(if (index == 0) Modifier.focusRequester(firstAmount) else Modifier),
            )
            if (payments.size > 2) {
                BendeyCompactIconButton(
                    onClick = { onPaymentsChange(payments.filterIndexed { i, _ -> i != index }) },
                    icon = Icons.Default.Delete,
                    contentDescription = "Quitar método ${index + 1}",
                    tint = BendeyColors.Error,
                )
            }
        }
        if (!isCash(line.method)) {
            CardTypeChoice(line, ::update)
            ReferenceField(line, ::update)
        }
    }
    BendeyTextButton(
        text = "Agregar otro método",
        icon = Icons.Default.Add,
        onClick = {
            val rest = payable - payments.sumOf { paymentAmount(it.amount) }
            val used = payments.map { it.method }
            val next = methods.firstOrNull { it.code !in used } ?: methods.firstOrNull()
            onPaymentsChange(
                payments + CheckoutPaymentDraft(next?.code ?: "cash", if (rest > 0.009) Money.amount(rest) else ""),
            )
        },
    )
}

/** Ecuador: la tarjeta va al SRI como débito (16) o crédito (19). En Perú no se pregunta. */
@Composable
private fun CardTypeChoice(payment: CheckoutPaymentDraft, onChange: (CheckoutPaymentDraft) -> Unit) {
    if (!TenantLocaleHolder.current.asksCardType(payment.method)) return
    val type = payment.cardType.ifBlank { "credit" }
    CheckoutChoiceGrid(
        listOf("credit" to "Crédito", "debit" to "Débito").map { (value, label) ->
            CheckoutChoice(label, selected = type == value) { onChange(payment.copy(cardType = value)) }
        },
    )
}

/** Casi nadie lo anota: ocupa un renglón y se abre solo si se va a escribir. */
@Composable
private fun ReferenceField(payment: CheckoutPaymentDraft, onChange: (CheckoutPaymentDraft) -> Unit) {
    var open by remember(payment.method) { mutableStateOf(payment.reference.isNotBlank()) }
    if (!open) {
        BendeyTextButton(
            text = "N.° de operación",
            icon = Icons.Default.Add,
            onClick = { open = true },
            contentPadding = PaddingValues(horizontal = BendeySpacing.xs),
        )
        return
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (payment.reference.isBlank()) focus.requestFocus() }
    BendeyTextField(
        value = payment.reference,
        onValueChange = { onChange(payment.copy(reference = it)) },
        label = "N.° de operación",
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

/** Método de una línea del pago dividido, con el mismo logo que los botones. */
@Composable
private fun MethodPicker(
    methods: List<PaymentMethodOption>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val ordered = remember(methods) { paymentMethodsInOrder(methods) }
    val current = ordered.firstOrNull { it.code == selected }
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(BendeyShapeTokens.md)
                .border(1.dp, BendeyColors.Outline, BendeyShapeTokens.md)
                .clickable(role = Role.DropdownList, onClickLabel = "Cambiar método") { open = true }
                .heightIn(min = 56.dp)
                .padding(horizontal = BendeySpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            current?.let { PaymentMethodLook.of(it).Badge() }
            Text(
                current?.name ?: selected,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Default.ExpandMore, contentDescription = null, tint = BendeyColors.OnSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ordered.forEach { method ->
                DropdownMenuItem(
                    text = { Text(method.name) },
                    leadingIcon = { PaymentMethodLook.of(method).Badge() },
                    onClick = {
                        open = false
                        if (method.code != selected) onSelect(method.code)
                    },
                )
            }
        }
    }
}
