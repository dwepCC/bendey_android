package com.bendey.restaurant.core.ui.checkout

import androidx.compose.runtime.DisposableEffect
import com.bendey.restaurant.core.domain.billing.ReceiptPdfFormat
import com.bendey.restaurant.core.domain.billing.ReceiptActionsState
import com.bendey.restaurant.core.domain.billing.ReceiptActions
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.bendey.restaurant.core.domain.locale.Money

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import com.bendey.restaurant.core.designsystem.theme.BendeyCardDefaults
import com.bendey.restaurant.core.designsystem.theme.BendeyShapeTokens
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.domain.billing.SalePrintData
import com.bendey.restaurant.core.domain.onboarding.FirstSaleMoment
import com.bendey.restaurant.core.domain.onboarding.shouldShowFirstSaleBand
import com.bendey.restaurant.core.domain.onboarding.wizard.WizardCopy
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.layout.adaptive.rememberBendeyAdaptiveProfile
import com.bendey.restaurant.core.ui.layout.adaptive.rememberPhysicalPortrait
import com.bendey.restaurant.core.ui.pos.PosPolishTokens
import java.text.NumberFormat
import java.util.Locale

@Composable
fun ReceiptPrintModal(
    open: Boolean,
    saleId: Int,
    printData: SalePrintData?,
    saleNumber: String,
    total: Double,
    actions: ReceiptActions,
    onConfigurePrinter: () -> Unit,
    onDismiss: () -> Unit,
    /** La impresión automática ya lo sacó en papel. */
    printed: Boolean = false,
    /** Por qué no salió la impresión automática, si se intentó. */
    printNote: String? = null,
    /**
     * R6: SOLO los flujos de cobro lo pasan, con el `first_sale` de la respuesta. El default (false)
     * es el de la reimpresión desde Ventas: nunca muestra la banda ni la hoja "Lo que sigue".
     */
    firstSale: Boolean = false,
    /** Ventas reabre un comprobante ya emitido: no es una venta recién registrada. */
    title: String = "Venta registrada",
    closeText: String = "Continuar",
) {
    if (!open) return

    LaunchedEffect(saleId, saleNumber) { actions.open(saleId, printData, printed, printNote) }
    // Cerrar la ventana corta el envío: WhatsApp no debe abrirse solo encima de la venta siguiente.
    DisposableEffect(saleId) { onDispose { actions.close() } }
    val shared by actions.state.collectAsState()
    val actionState = if (shared.saleId == saleId) shared else ReceiptActionsState()
    var showWhatsApp by rememberSaveable(saleId) { mutableStateOf(false) }
    var showPdf by rememberSaveable(saleId) { mutableStateOf(false) }
    var format by rememberSaveable { mutableStateOf(ReceiptPdfFormat.TICKET) }

    val showFirstSale = shouldShowFirstSaleBand(firstSale, open)
    if (showFirstSale) {
        // Prepara el momento (sin esperar nada): la hoja se abre al cerrar el recibo.
        LaunchedEffect(saleNumber) { runCatching { FirstSaleMoment.onReceiptShown(saleNumber) } }
    }
    val handleDismiss: () -> Unit = {
        if (showFirstSale) runCatching { FirstSaleMoment.onReceiptClosed() }
        onDismiss()
    }

    val profile = rememberBendeyAdaptiveProfile()
    val physicalPortrait = rememberPhysicalPortrait()
    val tabletLandscape = PosPolishTokens.usesPosTabletDialogLayout(profile, physicalPortrait)
    val dialogPadding = PosPolishTokens.dialogPadding(profile, physicalPortrait)
    val currency = remember { Money.currencyFormat() }

    val paidTotal = remember(printData, total) {
        val payments = printData?.payments.orEmpty()
        printData?.amountPaid?.takeIf { it > 0.0 } ?: if (payments.isEmpty()) total else payments.sumOf { it.amount }
    }
    val change = printData?.change?.takeIf { it > 0.0 } ?: (paidTotal - total).coerceAtLeast(0.0)

    if (showPdf) {
        ReceiptPdfViewer(
            saleNumber = saleNumber,
            format = format,
            onFormatChange = { format = it },
            loadPdf = actions::pdf,
            onDismiss = { showPdf = false },
        )
        return
    }

    Dialog(
        onDismissRequest = { if (showWhatsApp) showWhatsApp = false else handleDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            // Escribiendo el número, un toque afuera no debe perder la venta de vista.
            dismissOnClickOutside = !showWhatsApp,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(
                    if (PosPolishTokens.isTabletProfile(profile)) {
                        PosPolishTokens.dialogWidthFraction(profile, physicalPortrait)
                    } else {
                        0.94f
                    },
                )
                .wrapContentHeight()
                .heightIn(max = PosPolishTokens.receiptModalMaxHeight(profile, physicalPortrait))
                .border(BendeyCardDefaults.border, BendeyShapeTokens.xl),
            shape = BendeyShapeTokens.xl,
            color = BendeyColors.Surface,
            shadowElevation = 6.dp,
        ) {
            Column(modifier = Modifier.wrapContentHeight().verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (showWhatsApp) BendeySpacing.s4 else dialogPadding, end = BendeySpacing.xs, top = BendeySpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showWhatsApp) {
                        IconButton(onClick = { actions.clearNotice(); showWhatsApp = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(if (tabletLandscape) 40.dp else 36.dp)
                                .background(BendeyColors.PrimaryContainer, BendeyShapeTokens.md),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.Receipt,
                                contentDescription = null,
                                tint = BendeyColors.Primary,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = BendeySpacing.sm),
                    ) {
                        Text(
                            if (showWhatsApp) "Enviar por WhatsApp" else title,
                            style = if (tabletLandscape) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            saleNumber,
                            style = MaterialTheme.typography.bodySmall,
                            color = BendeyColors.OnSurfaceVariant,
                        )
                    }
                    IconButton(onClick = handleDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                if (showWhatsApp) {
                    ReceiptWhatsAppPanel(
                        state = actionState,
                        format = format,
                        onFormatChange = { format = it },
                        onSendLink = { phone, app -> actions.sendLink(phone, format, app) },
                        onSendPdf = { app -> actions.sendPdf(format, app) },
                        modifier = Modifier.padding(horizontal = dialogPadding, vertical = BendeySpacing.s16),
                    )
                    return@Column
                }

                if (showFirstSale) {
                    FirstSaleBand(
                        modifier = Modifier.padding(
                            start = dialogPadding,
                            end = dialogPadding,
                            bottom = BendeySpacing.xs,
                        ),
                    )
                }

                Column(
                    modifier = Modifier.padding(horizontal = dialogPadding),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(BendeyShapeTokens.lg)
                            .background(BendeyColors.PrimaryContainer.copy(alpha = 0.32f))
                            .border(1.dp, BendeyColors.Primary.copy(alpha = 0.18f), BendeyShapeTokens.lg)
                            .padding(horizontal = BendeySpacing.sm, vertical = BendeySpacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                "Total",
                                style = MaterialTheme.typography.labelMedium,
                                color = BendeyColors.OnSurfaceVariant,
                            )
                            Text(
                                currency.format(total),
                                style = if (tabletLandscape) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = BendeyColors.Primary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "Pagado",
                                style = MaterialTheme.typography.labelSmall,
                                color = BendeyColors.OnSurfaceVariant,
                            )
                            Text(
                                currency.format(paidTotal),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (change > 0.009) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = BendeySpacing.xxs)
                                .clip(BendeyShapeTokens.sm)
                                .background(BendeyColors.WarningContainer)
                                .padding(horizontal = BendeySpacing.sm, vertical = BendeySpacing.xxs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Vuelto", fontWeight = FontWeight.Bold, color = BendeyColors.OnWarning)
                            Text(
                                currency.format(change),
                                fontWeight = FontWeight.Bold,
                                color = BendeyColors.OnWarning,
                            )
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = BendeySpacing.sm),
                    color = BendeyColors.Outline.copy(alpha = 0.25f),
                )

                ReceiptMainActions(
                    state = actionState,
                    onPrint = actions::print,
                    onConfigurePrinter = {
                        handleDismiss()
                        onConfigurePrinter()
                    },
                    onView = { showPdf = true },
                    onWhatsApp = {
                        actions.clearNotice()
                        showWhatsApp = true
                    },
                    modifier = Modifier.padding(
                        horizontal = dialogPadding,
                        vertical = BendeySpacing.sm,
                    ),
                )

                // Antes: Box.clickable pintado a mano imitando un botón primario — mismo color y
                // forma que BendeyPrimaryButton, reimplementados en vez de reutilizados.
                BendeyPrimaryButton(
                    text = closeText,
                    onClick = handleDismiss,
                    modifier = Modifier.padding(horizontal = dialogPadding, vertical = BendeySpacing.sm),
                )
            }
        }
    }
}

/** R6: banda de éxito, no bloqueante y sin animaciones. */
@Composable
private fun FirstSaleBand(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(BendeyShapeTokens.lg)
            .background(BendeyColors.PrimaryContainer)
            .padding(horizontal = BendeySpacing.sm, vertical = BendeySpacing.xs)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            WizardCopy.FIRST_SALE_BAND_TITLE,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BendeyColors.Primary,
        )
        Text(
            WizardCopy.FIRST_SALE_BAND_BODY,
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
}
