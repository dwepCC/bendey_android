package com.bendey.restaurant.feature.subscription

// Los montos de la suscripción van en la moneda en que se cobra (soles, o la del país si la empresa le paga a un
// aliado): subscriptionMoney, y NO Money.format, que sigue a la moneda del negocio.
// El precio de lista del plan sí lleva su moneda (Ecuador: dólares): AvailablePlan.priceLabel.

import com.bendey.restaurant.core.ui.layout.BendeyContentWidth
import com.bendey.restaurant.core.ui.layout.bendeyCenteredMaxWidth
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.designsystem.components.BendeyCard
import com.bendey.restaurant.core.designsystem.components.BendeyStatusChip
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.resolvePublicAssetUrl
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import com.bendey.restaurant.core.domain.subscription.AvailablePlan
import com.bendey.restaurant.core.domain.subscription.BillingInvoice
import com.bendey.restaurant.core.domain.subscription.SubscriptionPayment
import com.bendey.restaurant.core.domain.subscription.subscriptionMoney
import com.bendey.restaurant.core.domain.time.TenantDateTime
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyEmptyState
import com.bendey.restaurant.core.ui.components.BendeyFormDialog
import com.bendey.restaurant.core.ui.components.BendeyLazyColumn
import com.bendey.restaurant.core.ui.layout.rememberBendeyLazyListContentPadding
import com.bendey.restaurant.core.ui.components.BendeyOption
import com.bendey.restaurant.core.ui.components.BendeyOutlinedButton
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import com.bendey.restaurant.core.ui.components.BendeySimpleSelect
import com.bendey.restaurant.core.ui.components.BendeySnackMessage
import com.bendey.restaurant.core.ui.components.BendeyTextField
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    onBack: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SubscriptionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BendeySnackMessage(
        message = state.snackMessage,
        onShow = onShowMessage,
        onConsume = viewModel::consumeSnackMessage,
    )

    Column(modifier.fillMaxSize().bendeyCenteredMaxWidth(BendeyContentWidth.Form)) {
        BendeyScreenToolbar(title = "Mi plan", onBack = onBack)

        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            val hub = state.hub
            if (hub == null && !state.loading) {
                BendeyEmptyState(
                    title = "No se pudo cargar tu suscripción",
                    description = state.error,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (hub != null) {
                BendeyLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = rememberLazyListState(),
                    contentPadding = rememberBendeyLazyListContentPadding(
                        includeBottomBar = false,
                        top = BendeySpacing.md,
                    ),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
                ) {
                    item(key = "banner") {
                        BendeyCard(contentPadding = PaddingValues(BendeySpacing.md)) {
                            Text(
                                hub.statusBanner.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = statusBannerTextColor(hub.statusBanner.variant),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    item(key = "plan-header") {
                        BendeyCard(contentPadding = PaddingValues(BendeySpacing.md)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        hub.subscription.planName.ifBlank { "Sin plan" },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "Vence: ${hub.subscription.nextBillingDate?.let { TenantDateTime.formatDateOrRaw(it) } ?: "—"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BendeyColors.OnSurfaceVariant,
                                    )
                                }
                                BendeyStatusChip(
                                    label = subscriptionStatusLabel(hub.subscription.status),
                                    accentColor = statusBannerColor(hub.statusBanner.variant),
                                )
                            }
                            if (hub.subscription.pendingAmount > 0) {
                                Text(
                                    "Pendiente: " + subscriptionMoney(hub.subscription.pendingAmount, hub.paymentConfig.currency),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BendeyColors.Error,
                                    modifier = Modifier.padding(top = BendeySpacing.xs),
                                )
                            }
                            if (hub.subscription.hasPendingPaymentReview) {
                                Text(
                                    "Tienes un pago en validación.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BendeyColors.OnSurfaceVariant,
                                    modifier = Modifier.padding(top = BendeySpacing.xxs),
                                )
                            }
                            // CON DEUDA SE PAGA; SIN DEUDA SE CONTRATA EL PROXIMO PERIODO; EN PRUEBA SE ELIGE UN PLAN.
                            //
                            // La prueba gratuita no se renueva (el backend bloquea re-emitir el plan
                            // gratis) ni genera deuda: el camino adelante es elegir un plan de la lista
                            // "Planes disponibles" de abajo. Los tiers los resuelve el backend
                            // (pkg/saas/billing_ux.go) para que web, Tauri y Android digan lo mismo.
                            val tier = hub.billingContext.urgencyTier
                            val isTrialExpired = tier == "trial_expired"
                            val isTrial = isTrialExpired || tier == "trial"
                            val porPagar = hub.invoices.count {
                                it.status == "pending" || it.status == "overdue"
                            }
                            if (isTrial) {
                                Text(
                                    if (isTrialExpired) {
                                        "Tu prueba gratuita terminó. Elige un plan abajo para seguir usando el sistema."
                                    } else {
                                        "Estás en tu prueba gratuita. Elige un plan abajo para continuar sin cortes al terminar."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isTrialExpired) BendeyColors.Error else BendeyColors.OnSurfaceVariant,
                                    modifier = Modifier.padding(top = BendeySpacing.sm),
                                )
                            } else if (hub.subscription.canSubmitPayment && porPagar > 0) {
                                BendeyPrimaryButton(
                                    text = "Pagar mi plan",
                                    onClick = viewModel::openPaymentDialog,
                                    modifier = Modifier.padding(top = BendeySpacing.sm),
                                )
                            } else if (hub.subscription.hasSubscription) {
                                BendeyPrimaryButton(
                                    text = if (hub.billingContext?.urgencyTier == "suspended") "Reactivar mi plan" else "Pagar por adelantado",
                                    onClick = viewModel::pedirConfirmacionDeRenovacion,
                                    loading = state.renovando,
                                    modifier = Modifier.padding(top = BendeySpacing.sm),
                                )
                            }
                        }
                    }
                    hub.documents?.let { docs ->
                        item(key = "documents") {
                            BendeyCard(contentPadding = PaddingValues(BendeySpacing.md)) {
                                Text(
                                    "Documentos electrónicos",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    if (docs.isUnlimited) {
                                        "Ilimitados"
                                    } else {
                                        "${docs.totalConsumed} / ${docs.totalAvailable} usados este ciclo"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BendeyColors.OnSurfaceVariant,
                                    modifier = Modifier.padding(top = BendeySpacing.xxs),
                                )
                                docs.warningMessage?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BendeyColors.Error,
                                        modifier = Modifier.padding(top = BendeySpacing.xxs),
                                    )
                                }
                            }
                        }
                    }
                    if (state.plans.isNotEmpty()) {
                        item(key = "plans-title") {
                            Text(
                                "Planes disponibles",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = BendeySpacing.xs),
                            )
                        }
                        items(state.plans, key = { "plan-${it.id}" }) { plan ->
                            PlanCard(
                                plan = plan,
                                isCurrent = plan.id == hub.subscription.planId,
                                onSelect = { viewModel.openPlanChangeDialog(plan) },
                            )
                        }
                    }
                    // EL ESTADO DE CUENTA: un renglón por período contratado.
                    //
                    // Es lo que vuelve legible el modelo nuevo —cada período es una obligación con su
                    // propio estado—. Sin esto, un cliente que renovó por adelantado veía dos pagos en
                    // el historial y ninguna forma de saber qué mes cubrió cada uno.
                    if (hub.invoices.isNotEmpty()) {
                        item(key = "invoices-title") {
                            Text(
                                "Estado de cuenta",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = BendeySpacing.xs),
                            )
                        }
                        items(hub.invoices, key = { "invoice-${it.id}" }) { inv ->
                            InvoiceRow(inv)
                        }
                    }
                    if (hub.payments.isNotEmpty()) {
                        item(key = "payments-title") {
                            Text(
                                "Historial de pagos",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = BendeySpacing.xs),
                            )
                        }
                        items(hub.payments, key = { "payment-${it.id}" }) { payment ->
                            PaymentRow(payment, viewModel.assetsBaseUrl)
                        }
                    }
                }
            }
        }
    }

    // CONTRATAR UN PERIODO ES UNA COMPRA, Y UNA COMPRA SE CONFIRMA.
    //
    // El boton ya se bloqueaba mientras respondia el servidor, pero eso no evita el segundo toque de
    // quien no vio pasar nada: cada confirmacion agrega OTRO mes, porque adelantarse varios periodos
    // es legitimo y el backend no puede distinguirlo de un descuido.
    if (state.confirmarRenovacion) {
        val sub = state.hub?.subscription
        val suspendido = state.hub?.billingContext?.urgencyTier == "suspended"
        BendeyAlertDialog(
            onDismissRequest = viewModel::cancelarRenovacion,
            title = { Text(if (suspendido) "¿Reactivar tu plan?" else "¿Pagar el siguiente período?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.xs)) {
                    Text(
                        buildString {
                            append("Vas a pagar un período de ")
                            append(sub?.planName?.ifBlank { "tu plan" } ?: "tu plan")
                            val monto = state.hub?.billingContext?.planAmount ?: 0.0
                            if (monto > 0) append(" por " + subscriptionMoney(monto, state.hub?.paymentConfig?.currency ?: "PEN"))
                            if (suspendido) {
                                append(". Empieza el día que pagues y vuelves a trabajar al subir tu comprobante.")
                            } else {
                                append(". Empieza cuando termina el que tienes ahora")
                                sub?.nextBillingDate?.takeIf { it.isNotBlank() }?.let {
                                    append(" (vence el " + it + ")")
                                }
                                append(", así que no pierdes los días que ya pagaste.")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                BendeyTextButton(text = "Continuar al pago", onClick = viewModel::renovar)
            },
            dismissButton = {
                BendeyTextButton(text = "Cancelar", onClick = viewModel::cancelarRenovacion)
            },
        )
    }

    if (state.paymentDialogOpen) {
        PaymentFormDialog(
            title = "Reportar pago",
            state = state,
            periodos = state.hub?.invoices.orEmpty()
                .filter { it.status == "pending" || it.status == "overdue" },
            onPeriodoChange = viewModel::elegirPeriodo,
            assetsBaseUrl = viewModel.assetsBaseUrl,
            onDismiss = viewModel::dismissPaymentDialog,
            onConfirm = viewModel::submitPayment,
            onAmountChange = { v -> viewModel.updatePaymentForm { it.copy(amount = v) } },
            onMethodChange = { v -> viewModel.updatePaymentForm { it.copy(paymentMethod = v) } },
            onReferenceChange = { v -> viewModel.updatePaymentForm { it.copy(reference = v) } },
            onNotesChange = { v -> viewModel.updatePaymentForm { it.copy(notes = v) } },
            onReceiptPicked = viewModel::pickReceipt,
        )
    }

    val cotizacion = state.planChangeEstimate
    if (state.planChangeDialogOpen && cotizacion?.esBaja == true) {
        // Bajar de plan no se paga: se confirma y empieza con el período siguiente.
        BendeyAlertDialog(
            onDismissRequest = viewModel::dismissPlanChangeDialog,
            title = { Text("Cambiar a ${state.planChangeTarget?.name.orEmpty()}") },
            text = {
                Text(
                    "No pagas nada ahora. Sigues con tu plan actual hasta el " +
                        fechaCorta(cotizacion.periodEnd) + " y desde tu próximo período pasas a " +
                        state.planChangeTarget?.name.orEmpty() + ".",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                BendeyTextButton(text = "Programar cambio", onClick = viewModel::submitPlanChange)
            },
            dismissButton = {
                BendeyTextButton(text = "Cancelar", onClick = viewModel::dismissPlanChangeDialog)
            },
        )
    } else if (state.planChangeDialogOpen && cotizacion != null) {
        PaymentFormDialog(
            title = "Cambiar a ${state.planChangeTarget?.name.orEmpty()}: pagas " + cotizacion.payLabel,
            state = state,
            // Un cambio de plan no se cobra contra un período existente: lo aprueba el Panel Central.
            periodos = emptyList(),
            onPeriodoChange = {},
            assetsBaseUrl = viewModel.assetsBaseUrl,
            onDismiss = viewModel::dismissPlanChangeDialog,
            onConfirm = viewModel::submitPlanChange,
            onAmountChange = { v -> viewModel.updatePaymentForm { it.copy(amount = v) } },
            onMethodChange = { v -> viewModel.updatePaymentForm { it.copy(paymentMethod = v) } },
            onReferenceChange = { v -> viewModel.updatePaymentForm { it.copy(reference = v) } },
            onNotesChange = { v -> viewModel.updatePaymentForm { it.copy(notes = v) } },
            onReceiptPicked = viewModel::pickReceipt,
        )
    }
}

/** "2026-12-06T23:59:59-05:00" → "06/12/2026". */
private fun fechaCorta(iso: String): String {
    val d = iso.take(10).split("-")
    return if (d.size == 3) "${d[2]}/${d[1]}/${d[0]}" else iso
}

@Composable
private fun PlanCard(plan: AvailablePlan, isCurrent: Boolean, onSelect: () -> Unit) {
    BendeyCard(contentPadding = PaddingValues(BendeySpacing.md)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
            Column(modifier = Modifier.weight(1f)) {
                Row {
                    Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (plan.featured) {
                        Text(
                            "  ★ Popular",
                            style = MaterialTheme.typography.labelMedium,
                            color = BendeyColors.Primary,
                        )
                    }
                }
                Text(
                    plan.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            Text(
                plan.priceLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (isCurrent) {
            Row(
                modifier = Modifier.padding(top = BendeySpacing.sm),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BendeyColors.Primary)
                Text(
                    " Plan actual",
                    style = MaterialTheme.typography.labelMedium,
                    color = BendeyColors.Primary,
                )
            }
        } else {
            BendeyOutlinedButton(
                text = "Cambiar a este plan",
                onClick = onSelect,
                fillWidth = true,
                modifier = Modifier.padding(top = BendeySpacing.sm),
            )
        }
    }
}

@Composable
private fun InvoiceRow(inv: BillingInvoice) {
    BendeyCard(contentPadding = PaddingValues(BendeySpacing.md)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
            // weight(1f): el texto largo cede ante el monto y el estado; sin él la columna toma todo el
            // ancho y empuja «S/ 99.00» y el chip a una columna de una letra por línea en el teléfono.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    TenantDateTime.formatDateOrRaw(inv.periodStart) + " → " + TenantDateTime.formatDateOrRaw(inv.periodEnd),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    // Pagado dice CUANDO; pendiente dice HASTA CUANDO. Es la pregunta distinta que
                    // tiene el cliente en cada caso.
                    if (inv.paidAt.isNotBlank()) "Pagado el " + TenantDateTime.formatDateOrRaw(inv.paidAt) else "Vence " + TenantDateTime.formatDateOrRaw(inv.dueDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(
                    subscriptionMoney(inv.amount, inv.currency),
                    style = MaterialTheme.typography.bodyMedium,
                )
                BendeyStatusChip(
                    label = invoiceStatusLabel(inv.status),
                    accentColor = invoiceStatusColor(inv.status),
                )
            }
        }
    }
}

@Composable
private fun PaymentRow(payment: SubscriptionPayment, assetsBaseUrl: String?) {
    var verComprobante by remember { mutableStateOf(false) }
    BendeyCard(contentPadding = PaddingValues(BendeySpacing.md)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BendeySpacing.sm)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    payment.newPlanName?.let { "Cambio a $it" } ?: "Pago del período",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    TenantDateTime.formatDateTimeOrRaw(payment.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(subscriptionMoney(payment.amount, payment.currency), style = MaterialTheme.typography.bodyMedium)
                BendeyStatusChip(
                    label = paymentStatusLabel(payment.status),
                    accentColor = paymentStatusColor(payment.status),
                )
            }
        }
        payment.rejectReason?.takeIf { it.isNotBlank() }?.let {
            Text(
                "Motivo: $it",
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.Error,
                modifier = Modifier.padding(top = BendeySpacing.xxs),
            )
        }
        // EL COMPROBANTE ES SUYO y tiene derecho a volver a verlo sin pedirlo por WhatsApp. Solo se
        // ofrece para imágenes: un PDF no se puede dibujar aquí, y un enlace que no abre nada es peor
        // que no tener enlace.
        if (esImagen(payment.receiptUrl)) {
            Text(
                "Ver mi comprobante",
                style = MaterialTheme.typography.labelLarge,
                color = BendeyColors.Primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .padding(top = BendeySpacing.xs)
                    .clickable { verComprobante = true },
            )
        }
    }

    if (verComprobante) {
        VisorDeImagen(
            url = resolvePublicAssetUrl(assetsBaseUrl, payment.receiptUrl),
            titulo = "Comprobante enviado",
            onClose = { verComprobante = false },
        )
    }
}

/** Los formatos que el visor puede dibujar. El backend acepta además PDF. */
private fun esImagen(url: String): Boolean {
    val limpia = url.substringBefore('?').lowercase()
    return limpia.endsWith(".jpg") || limpia.endsWith(".jpeg") ||
        limpia.endsWith(".png") || limpia.endsWith(".webp")
}

private val PAYMENT_METHOD_OPTIONS = listOf(
    BendeyOption("yape", "Yape"),
    BendeyOption("plin", "Plin"),
    BendeyOption("transfer", "Transferencia"),
    BendeyOption("deposit", "Depósito"),
)

@Composable
private fun PaymentFormDialog(
    title: String,
    state: SubscriptionUiState,
    periodos: List<BillingInvoice>,
    onPeriodoChange: (Int) -> Unit,
    assetsBaseUrl: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onAmountChange: (String) -> Unit,
    onMethodChange: (String) -> Unit,
    onReferenceChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onReceiptPicked: (ByteArray, String, String) -> Unit,
) {
    val context = LocalContext.current
    val form = state.paymentForm
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val bytes = readReceiptBytes(context, it) ?: return@let
            val mime = context.contentResolver.getType(it) ?: "image/jpeg"
            val ext = if (mime.contains("pdf")) "pdf" else "jpg"
            onReceiptPicked(bytes, mime, "comprobante.$ext")
        }
    }

    BendeyFormDialog(
        onDismissRequest = onDismiss,
        title = title,
        confirmText = "Enviar",
        loading = state.submitting,
        confirmEnabled = form.amount.isNotBlank() && form.receipt != null,
        enableContentScroll = true,
        validationError = state.error,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    ) {
        // QUE PERIODO SE ESTA PAGANDO. Es el dato que convierte el comprobante en algo
        // aprobable: sin él el pago queda sin obligación que cerrar y el Panel Central lo rechaza.
        if (periodos.isNotEmpty()) {
            BendeySimpleSelect(
                options = periodos.map {
                    BendeyOption(it.id.toString(), "Vence " + TenantDateTime.formatDateOrRaw(it.periodEnd) + " · " + subscriptionMoney(it.amount, it.currency))
                },
                selectedValue = form.cicloId?.toString(),
                onSelect = { v -> v.toIntOrNull()?.let(onPeriodoChange) },
                label = "Período que estás pagando",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        BendeyTextField(
            value = form.amount,
            onValueChange = onAmountChange,
            label = "Monto (" + (if (state.hub?.paymentConfig?.currency == "USD") "$" else "S/") + ")",
            modifier = Modifier.fillMaxWidth(),
        )
        // Los métodos activos salen del Panel Central: si allá se apaga Plin, aquí deja de ofrecerse.
        // La lista fija queda solo por si el hub todavía no cargó.
        val metodos = state.hub?.paymentConfig?.methods.orEmpty()
            .filter { it.enabled }
            .map { BendeyOption(it.key, it.label) }
            .ifEmpty {
                // Yape y Plin son de Perú.
                PAYMENT_METHOD_OPTIONS.filter { TenantLocaleHolder.current.isPeru || it.value !in setOf("yape", "plin") }
            }
        BendeySimpleSelect(
            options = metodos,
            selectedValue = form.paymentMethod,
            onSelect = onMethodChange,
            label = "Método de pago",
            modifier = Modifier.fillMaxWidth(),
        )
        // El QR o las cuentas del método recién elegido, justo entre elegirlo y adjuntar la captura,
        // que es el momento en que hacen falta.
        state.hub?.paymentConfig?.let { cfg ->
            MetodoDePagoElegido(
                metodo = form.paymentMethod,
                cfg = cfg,
                assetsBaseUrl = assetsBaseUrl,
            )
        }
        BendeyTextField(
            value = form.reference,
            onValueChange = onReferenceChange,
            label = "Referencia (opcional)",
            modifier = Modifier.fillMaxWidth(),
        )
        BendeyTextField(
            value = form.notes,
            onValueChange = onNotesChange,
            label = "Notas (opcional)",
            modifier = Modifier.fillMaxWidth(),
        )
        HorizontalDivider(color = BendeyColors.Outline.copy(alpha = 0.5f))
        BendeyOutlinedButton(
            text = form.receipt?.fileName ?: "Adjuntar comprobante",
            onClick = { launcher.launch("*/*") },
            fillWidth = true,
        )
        if (form.receipt != null) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(Icons.Default.AttachFile, contentDescription = null, tint = BendeyColors.Primary)
                Text(
                    " Comprobante adjunto",
                    style = MaterialTheme.typography.bodySmall,
                    color = BendeyColors.OnSurfaceVariant,
                )
            }
        }
    }
}

private fun readReceiptBytes(context: android.content.Context, uri: Uri): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        ByteArrayOutputStream().apply { input.copyTo(this) }.toByteArray()
    }
}.getOrNull()

private fun statusBannerColor(variant: String) = when (variant) {
    "danger" -> BendeyColors.Error
    "warning" -> BendeyColors.Warning
    "success" -> BendeyColors.Primary
    else -> BendeyColors.OnSurfaceVariant
}

/** Variante de [statusBannerColor] apta para TEXTO sobre blanco (el relleno de aviso no llega a 4,5:1). */
private fun statusBannerTextColor(variant: String) = when (variant) {
    "danger" -> BendeyColors.ErrorText
    "warning" -> BendeyColors.WarningText
    else -> statusBannerColor(variant)
}

private fun paymentStatusColor(status: String) = when (status.lowercase()) {
    "approved" -> BendeyColors.Primary
    "rejected" -> BendeyColors.Error
    else -> BendeyColors.Warning
}

private fun paymentStatusLabel(status: String) = when (status.lowercase()) {
    "approved" -> "Aprobado"
    "rejected" -> "Rechazado"
    // `pending_review` es el estado real de todo comprobante que sube el cliente; sin este caso la
    // ficha mostraba la cadena cruda del backend.
    "pending_review", "pending" -> "En revisión"
    else -> status.ifBlank { "—" }
}

private fun subscriptionStatusLabel(status: String) = when (status.lowercase()) {
    "active" -> "Activo"
    "trial" -> "Prueba"
    "grace" -> "Periodo de gracia"
    "suspended" -> "Suspendido"
    "blocked" -> "Bloqueado"
    "provisional_active" -> "Provisional"
    "expired" -> "Vencido"
    "cancelled", "canceled" -> "Cancelado"
    "pending" -> "Pendiente"
    else -> status.ifBlank { "—" }
}

private fun invoiceStatusColor(status: String) = when (status.lowercase()) {
    "paid" -> BendeyColors.Success
    "overdue" -> BendeyColors.Error
    "cancelled" -> BendeyColors.OnSurfaceVariant
    else -> BendeyColors.Warning
}

private fun invoiceStatusLabel(status: String) = when (status.lowercase()) {
    "paid" -> "Pagado"
    "pending" -> "Por pagar"
    "overdue" -> "Vencido"
    "voided" -> "Anulado"
    "cancelled" -> "Anulado"
    else -> status.ifBlank { "—" }
}
