package com.bendey.restaurant.core.ui.checkout

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.designsystem.theme.BendeyCardDefaults
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.billing.CheckoutDiscountMode
import com.bendey.restaurant.core.domain.billing.CheckoutMeta
import com.bendey.restaurant.core.domain.billing.CheckoutPaymentDraft
import com.bendey.restaurant.core.domain.billing.ContactBrief
import com.bendey.restaurant.core.domain.billing.DocumentSeries
import com.bendey.restaurant.core.domain.billing.PaymentMethodOption
import com.bendey.restaurant.core.domain.billing.PaymentStatus
import com.bendey.restaurant.core.domain.billing.calcCheckoutDiscountAmount
import com.bendey.restaurant.core.domain.billing.calcPayableTotal
import com.bendey.restaurant.core.domain.billing.checkoutContactIsValid
import com.bendey.restaurant.core.domain.billing.filterRestaurantCheckoutSeries
import com.bendey.restaurant.core.domain.billing.firstSeriesForDocTypeKey
import com.bendey.restaurant.core.domain.billing.formatServiceChargeLabel
import com.bendey.restaurant.core.domain.billing.groupCheckoutDocTypesWithLocked
import com.bendey.restaurant.core.domain.billing.normalizeDocTypeKey
import com.bendey.restaurant.core.domain.billing.paymentStatus
import com.bendey.restaurant.core.domain.billing.roundSunat
import com.bendey.restaurant.core.domain.billing.seriesForDocType
import com.bendey.restaurant.core.domain.billing.singlePayment
import com.bendey.restaurant.core.domain.billing.splitPayments
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.Money
import com.bendey.restaurant.core.domain.tips.TipCopy
import com.bendey.restaurant.core.domain.tips.TipRules
import com.bendey.restaurant.core.domain.tips.TipsText
import com.bendey.restaurant.core.ui.components.BendeyDecimalTextField
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeySearchableSelect
import com.bendey.restaurant.core.ui.components.BendeySecondaryButton
import com.bendey.restaurant.core.ui.components.BendeySelectOption
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyVerticalScrollColumn
import com.bendey.restaurant.core.ui.layout.adaptive.rememberBendeyAdaptiveProfile
import com.bendey.restaurant.core.ui.layout.adaptive.rememberPhysicalPortrait
import com.bendey.restaurant.core.ui.pos.PosPolishTokens

private val CashFallback =
    PaymentMethodOption(id = 0, name = "Efectivo", code = "cash", destinationType = "cash", active = true)

@Composable
fun CheckoutDialog(
    open: Boolean,
    title: String,
    loading: Boolean,
    metaLoading: Boolean,
    meta: CheckoutMeta?,
    rawTotal: Double,
    discountMode: CheckoutDiscountMode,
    discountValue: String,
    allowDiscount: Boolean,
    /** Si no es null y el descuento no está permitido, se muestra este motivo en su lugar (control de descuentos). */
    discountLockedHint: String? = null,
    payments: List<CheckoutPaymentDraft>,
    seriesId: Int?,
    docType: String,
    contactId: Int?,
    error: String?,
    /**
     * Recargo al Consumo (RC) YA CALCULADO por el llamador (ver `calcServiceChargePreview`) —
     * este diálogo solo lo suma al total a cobrar y lo muestra. El backend vuelve a calcularlo y
     * a congelarlo al crear la venta; esto es solo una previsualización para que el cajero cobre
     * el monto correcto.
     */
    serviceChargeAmount: Double = 0.0,
    /** Porcentaje configurado de RC (ej. 5 para 5%), solo para el label ("RC 5%"). */
    serviceChargeRate: Double = 0.0,
    /** Tarifa de delivery (D2.0): fuera de la base del descuento (el RC ya viene calculado sin ella). */
    nonDiscountableAmount: Double = 0.0,
    lockedSeries: List<DocumentSeries> = emptyList(),
    onLockedDocTypeSelect: () -> Unit = {},
    extraBeforePayments: @Composable () -> Unit = {},
    /** Bloque opcional «Propina» (null = sin propinas, p. ej. cobro que no las admite). */
    tip: CheckoutTipState? = null,
    onDismiss: () -> Unit,
    onSeriesChange: (Int, String) -> Unit,
    onContactChange: (Int) -> Unit,
    onAddContact: (() -> Unit)? = null,
    onDiscountModeChange: (CheckoutDiscountMode) -> Unit,
    onDiscountValueChange: (String) -> Unit,
    onPaymentsChange: (List<CheckoutPaymentDraft>) -> Unit,
    onConfirm: () -> Unit,
) {
    if (!open) return

    val profile = rememberBendeyAdaptiveProfile()
    val physicalPortrait = rememberPhysicalPortrait()
    val twoColumns = PosPolishTokens.usesPosTabletDialogLayout(profile, physicalPortrait)
    val sectionGap = PosPolishTokens.dialogSectionGap(profile, physicalPortrait)

    val series = remember(meta) { meta?.let { filterRestaurantCheckoutSeries(it.series, it.sunatEnabled) }.orEmpty() }
    val methods = meta?.paymentMethods.orEmpty().ifEmpty { listOf(CashFallback) }
    val isCash = { code: String -> methods.any { it.code == code && it.isCash } || code.equals("cash", ignoreCase = true) }

    val discount = calcCheckoutDiscountAmount(rawTotal, discountMode, discountNumber(discountValue), nonDiscountableAmount)
    val payable = roundSunat(
        calcPayableTotal(rawTotal, discountMode, discountNumber(discountValue), nonDiscountableAmount) + serviceChargeAmount,
    )
    val status = paymentStatus(payments, payable, isCash)
    val canConfirm = seriesId != null && contactId != null && status.canCharge && tip.allowsConfirm() && !loading && !metaLoading

    val saleBlock: @Composable () -> Unit = {
        DocTypeChoice(series, docType, lockedSeries, onLockedDocTypeSelect, onSeriesChange)
        SeriesChoice(seriesForDocType(series, docType), seriesId, onSeriesChange)
        ContactChoice(
            contacts = meta?.contacts.orEmpty(),
            selectedId = contactId,
            docType = docType,
            sunatCode = series.firstOrNull { it.id == seriesId }?.sunatCode,
            onSelect = onContactChange,
            onAddContact = onAddContact,
        )
        extraBeforePayments()
    }
    val paymentBlock: @Composable () -> Unit = {
        CheckoutPaymentSection(methods, payments, payable, isCash, onPaymentsChange)
    }
    val optionsBlock: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            if (allowDiscount) {
                CheckoutOptionRow("Descuento", if (discount > 0) "− ${Money.format(discount)}" else "No") {
                    DiscountFields(discountMode, discountValue, onDiscountModeChange, onDiscountValueChange)
                }
            } else if (discountLockedHint != null) {
                HorizontalDivider(color = BendeyColors.Outline)
                Text(
                    "Descuento: $discountLockedHint",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                    modifier = Modifier.padding(vertical = BendeySpacing.sm),
                )
            }
            tip?.let {
                val amount = if (TipRules.hasTip(it.draft)) TipsText.money(TipRules.parse(it.draft.amount) ?: 0.0) else "No"
                CheckoutOptionRow(TipCopy.TITLE, amount) {
                    CheckoutTipSection(
                        state = it,
                        payableTotal = payable,
                        methods = methods,
                        defaultMethodCode = payments.firstOrNull()?.method?.ifBlank { null } ?: methods.first().code,
                    )
                }
            }
            if (methods.size > 1) {
                val split = payments.size > 1
                OptionLine("Pagar con dos métodos", if (split) "Sí" else "No", if (split) "Volver a uno solo" else "Dividir", open = null) {
                    val first = payments.firstOrNull() ?: CheckoutPaymentDraft(methods.first().code, "")
                    onPaymentsChange(
                        if (split) {
                            listOf(singlePayment(first, first.method, payable, isCash(first.method)))
                        } else {
                            splitPayments(first, methods.map { it.code }, payable)
                        },
                    )
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!loading) onDismiss() },
        // Sin esto la ventana no se entera del teclado y el botón de cobrar queda tapado.
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .fillMaxWidth(if (PosPolishTokens.isTabletProfile(profile)) PosPolishTokens.dialogWidthFraction(profile, physicalPortrait) else 0.96f)
                .heightIn(max = PosPolishTokens.dialogMaxHeight(profile, physicalPortrait))
                .border(BendeyCardDefaults.border, BendeyShapeTokens.xl),
            shape = BendeyShapeTokens.xl,
            color = BendeyColors.Surface,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
        ) {
            Column(Modifier.padding(BendeySpacing.md)) {
                CheckoutHeader(title, payable, rawTotal, discount, serviceChargeAmount, serviceChargeRate)
                BendeyVerticalScrollColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(top = BendeySpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(sectionGap),
                    wrapHeight = true,
                ) {
                    if (metaLoading) {
                        Text("Cargando comprobantes y métodos…", color = BendeyColors.OnSurfaceVariant)
                    } else if (twoColumns) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BendeySpacing.lg)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sectionGap)) {
                                saleBlock()
                                optionsBlock()
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sectionGap)) { paymentBlock() }
                        }
                    } else {
                        saleBlock()
                        paymentBlock()
                        optionsBlock()
                    }
                }
                if (!metaLoading) PaymentStatusLine(status)
                error?.let {
                    Text(
                        it,
                        color = BendeyColors.Error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = BendeySpacing.xs),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = BendeySpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
                ) {
                    BendeySecondaryButton(
                        text = "Cancelar",
                        onClick = onDismiss,
                        enabled = !loading,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    BendeyPrimaryButton(
                        text = if (loading) "Procesando…" else "Cobrar ${Money.format(payable)}",
                        onClick = onConfirm,
                        enabled = canConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

private fun discountNumber(text: String): Double = text.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

/** El total va en una línea: se repite en el botón, así que no necesita una tarjeta para él solo. */
@Composable
private fun CheckoutHeader(
    title: String,
    payable: Double,
    rawTotal: Double,
    discount: Double,
    serviceCharge: Double,
    serviceChargeRate: Double,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = BendeyColors.OnSurface,
            modifier = Modifier.weight(1f),
        )
        Text(Money.format(payable), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BendeyColors.OnSurface)
    }
    if (discount <= 0 && serviceCharge <= 0) return
    val parts = buildList {
        add("Subtotal ${Money.format(rawTotal)}")
        if (discount > 0) add("Descuento − ${Money.format(discount)}")
        if (serviceCharge > 0) add("${formatServiceChargeLabel(serviceChargeRate)} ${Money.format(serviceCharge)}")
    }
    Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = BendeyColors.OnSurfaceVariant)
}

@Composable
private fun DocTypeChoice(
    series: List<DocumentSeries>,
    docType: String,
    lockedSeries: List<DocumentSeries>,
    onLockedSelect: () -> Unit,
    onSeriesChange: (Int, String) -> Unit,
) {
    val groups = remember(series, lockedSeries) { groupCheckoutDocTypesWithLocked(series, lockedSeries) }
    if (groups.isEmpty()) {
        Text("Esta sucursal no tiene series para cobrar. Agrégalas en Configuración.", color = BendeyColors.Error)
        return
    }
    val selectedKey = normalizeDocTypeKey(docType)
    CheckoutChoiceGrid(
        groups.map { group ->
            CheckoutChoice(group.label, selected = !group.locked && group.key == selectedKey, locked = group.locked) {
                if (group.locked) onLockedSelect() else firstSeriesForDocTypeKey(series, group.key)?.let { onSeriesChange(it.id, it.docType) }
            }
        },
    )
}

/** La serie se asigna sola. Solo si la sucursal tiene dos del mismo comprobante se dice cuál va y se puede cambiar. */
@Composable
private fun SeriesChoice(options: List<DocumentSeries>, seriesId: Int?, onSeriesChange: (Int, String) -> Unit) {
    if (options.size < 2) return
    var choosing by remember(seriesId) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Serie ${options.firstOrNull { it.id == seriesId }?.series?.trim().orEmpty()}",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        BendeyTextButton(text = if (choosing) "Cerrar" else "Cambiar", onClick = { choosing = !choosing })
    }
    if (choosing) {
        CheckoutChoiceGrid(
            options.map { item ->
                CheckoutChoice(item.series.trim(), selected = item.id == seriesId) { onSeriesChange(item.id, item.docType) }
            },
        )
    }
}

@Composable
private fun ContactChoice(
    contacts: List<ContactBrief>,
    selectedId: Int?,
    docType: String,
    sunatCode: String?,
    onSelect: (Int) -> Unit,
    onAddContact: (() -> Unit)?,
) {
    val selected = contacts.firstOrNull { it.id == selectedId }
    val valid = checkoutContactIsValid(selected, docType, sunatCode)
    var changing by remember(selectedId) { mutableStateOf(false) }
    val open = changing || !valid
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        if (!open) {
            Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Person, contentDescription = "Cliente", tint = BendeyColors.OnSurfaceVariant)
                Text(
                    selected?.displayLabel.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                BendeyTextButton(text = "Cambiar", onClick = { changing = true })
            }
            return@Column
        }
        if (selected != null && !valid) {
            Text(
                "La ${LabelKey.DOC_INVOICE.text.lowercase()} necesita un cliente con ${LabelKey.TAX_ID.text}.",
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.WarningText,
            )
        }
        BendeySearchableSelect(
            options = contacts.map { BendeySelectOption(it.id, it.displayLabel) },
            selectedId = selectedId,
            onSelect = {
                changing = false
                onSelect(it)
            },
            label = "Cliente",
            placeholder = "Buscar cliente…",
            modifier = Modifier.fillMaxWidth(),
        )
        // Sin esto había que salir de la venta a Clientes y volver — un tenant nuevo sin
        // clientes cargados todavía no podía ni empezar a cobrar. Igual que "Nuevo" en Tauri.
        Row {
            if (onAddContact != null) BendeyTextButton(text = "+ Nuevo cliente", onClick = onAddContact)
            if (changing && valid) BendeyTextButton(text = "Dejar como está", onClick = { changing = false })
        }
    }
}

@Composable
private fun DiscountFields(
    mode: CheckoutDiscountMode,
    value: String,
    onModeChange: (CheckoutDiscountMode) -> Unit,
    onValueChange: (String) -> Unit,
) {
    val percent = mode == CheckoutDiscountMode.PERCENT
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
            BendeyFilterChip(selected = percent, onClick = { onModeChange(CheckoutDiscountMode.PERCENT) }, text = "Porcentaje")
            BendeyFilterChip(selected = !percent, onClick = { onModeChange(CheckoutDiscountMode.AMOUNT) }, text = "Monto fijo")
        }
        BendeyDecimalTextField(
            // «0» es "sin descuento": se ve vacío para no tener que borrarlo antes de escribir.
            value = if (value.trim() == "0") "" else value,
            onValueChange = onValueChange,
            label = if (percent) "Descuento (%)" else "Descuento (${Money.symbol})",
            minDecimals = if (percent) 0 else 2,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Siempre a la vista, encima del botón: el vuelto, lo que falta o por qué todavía no se puede cobrar. */
@Composable
private fun PaymentStatusLine(status: PaymentStatus) {
    val (label, amount) = when (status) {
        is PaymentStatus.Change -> "Vuelto" to Money.format(status.amount)
        is PaymentStatus.Missing -> "Falta" to Money.format(status.amount)
        PaymentStatus.NoChangeWithoutCash -> "Solo el efectivo da vuelto: baja el otro monto" to ""
        // Falta un monto: ya lo pide el título de los pagos.
        PaymentStatus.EmptyLine, PaymentStatus.Exact -> return
    }
    val background: Color
    val content: Color
    if (status.canCharge) {
        background = BendeyColors.SuccessContainer
        content = BendeyColors.SuccessText
    } else {
        background = BendeyColors.ErrorContainer
        content = BendeyColors.ErrorText
    }
    Surface(
        color = background,
        shape = BendeyShapeTokens.md,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = BendeySpacing.sm)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            Modifier.padding(horizontal = BendeySpacing.sm, vertical = BendeySpacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = content, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(amount, color = content, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

