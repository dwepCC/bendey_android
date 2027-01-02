package com.bendey.restaurant.core.ui.checkout

import com.bendey.restaurant.core.domain.billing.receiptClientPhone
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.billing.ReceiptActionsState
import com.bendey.restaurant.core.domain.billing.ReceiptPdfFormat
import com.bendey.restaurant.core.domain.billing.ReceiptTask
import com.bendey.restaurant.core.domain.billing.WhatsAppApp
import com.bendey.restaurant.core.domain.billing.whatsAppNumber
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import com.bendey.restaurant.core.ui.R
import com.bendey.restaurant.core.ui.components.BendeyAlert
import com.bendey.restaurant.core.ui.components.BendeyAlertAction
import com.bendey.restaurant.core.ui.components.BendeyAlertSeverity
import com.bendey.restaurant.core.designsystem.components.BendeyFilterChip
import com.bendey.restaurant.core.ui.components.BendeyOutlinedButton
import com.bendey.restaurant.core.ui.components.BendeyTextField

// El verde oscuro de WhatsApp: el claro no da contraste suficiente con texto blanco.
private val WhatsAppGreen = Color(0xFF008069)

/** Imprimir, ver y enviar: lo que se hace con el comprobante recién emitido. */
@Composable
internal fun ReceiptMainActions(
    state: ReceiptActionsState,
    onPrint: () -> Unit,
    onConfigurePrinter: () -> Unit,
    onView: () -> Unit,
    onWhatsApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var askPrinter by remember(state.saleId) { mutableStateOf(false) }
    val enabled = state.running == null && state.printData != null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(BendeySpacing.s8)) {
        if (askPrinter && !state.hasPrinter) {
            BendeyAlert(
                severity = BendeyAlertSeverity.Warning,
                message = "Este equipo no tiene una impresora configurada.",
                primaryAction = BendeyAlertAction("Configurar", onConfigurePrinter),
                onDismiss = { askPrinter = false },
            )
        } else {
            ReceiptNoticeAlert(state)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s8)) {
            BendeyOutlinedButton(
                text = when {
                    state.running == ReceiptTask.PRINT -> "Imprimiendo…"
                    state.printed -> "Reimprimir"
                    else -> "Imprimir"
                },
                onClick = { if (state.hasPrinter) onPrint() else askPrinter = true },
                enabled = enabled,
                icon = Icons.Default.Print,
                modifier = Modifier.weight(1f),
            )
            BendeyOutlinedButton(
                text = "Ver ticket",
                onClick = onView,
                enabled = enabled,
                icon = Icons.Default.Visibility,
                modifier = Modifier.weight(1f),
            )
        }
        WhatsAppButton("Enviar por WhatsApp", onWhatsApp, enabled = enabled)
    }
}

@Composable
private fun ReceiptNoticeAlert(state: ReceiptActionsState) {
    state.notice?.let {
        BendeyAlert(
            severity = if (it.isError) BendeyAlertSeverity.Danger else BendeyAlertSeverity.Success,
            message = it.text,
        )
    }
}

@Composable
private fun WhatsAppButton(text: String, onClick: () -> Unit, enabled: Boolean, loading: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = BendeySpacing.buttonHeight),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(painterResource(R.drawable.ic_whatsapp), contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = BendeySpacing.s8))
    }
}

@Composable
internal fun ReceiptFormatChips(selected: ReceiptPdfFormat, onSelect: (ReceiptPdfFormat) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s8)) {
        ReceiptPdfFormat.entries.forEach { BendeyFilterChip(selected = it == selected, onClick = { onSelect(it) }, text = it.label) }
    }
}

/** El número, el formato y las dos formas de enviar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReceiptWhatsAppPanel(
    state: ReceiptActionsState,
    format: ReceiptPdfFormat,
    onFormatChange: (ReceiptPdfFormat) -> Unit,
    onSendLink: (phone: String?, app: WhatsAppApp?) -> Unit,
    onSendPdf: (app: WhatsAppApp?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val savedPhone = state.printData?.receiptClientPhone().orEmpty()
    var phone by rememberSaveable(state.saleId) { mutableStateOf(savedPhone) }
    var showError by rememberSaveable(state.saleId) { mutableStateOf(false) }
    var app by remember(state.whatsApps) { mutableStateOf(state.whatsApps.firstOrNull()) }
    val enabled = state.running == null

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
        ReceiptNoticeAlert(state)
        BendeyTextField(
            value = phone,
            onValueChange = { text -> phone = text.filter { it.isDigit() || it in "+ -" }.take(20); showError = false },
            label = "Número de WhatsApp",
            placeholder = if (TenantLocaleHolder.current.isPeru) "987 654 321" else "0987 654 321",
            isError = showError,
            supportingText = if (showError) {
                "Revisa el número. Si es de otro país, escríbelo con + y su código."
            } else {
                "Si lo dejas vacío, eliges el contacto en WhatsApp."
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s16),
            verticalArrangement = Arrangement.spacedBy(BendeySpacing.s8),
        ) {
            Column {
                OptionLabel("Formato")
                ReceiptFormatChips(format, onFormatChange)
            }
            if (state.whatsApps.size > 1) {
                Column {
                    OptionLabel("Enviar desde")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(BendeySpacing.s8)) {
                        state.whatsApps.forEach { option ->
                            BendeyFilterChip(selected = option == app, onClick = { app = option }, text = option.label)
                        }
                    }
                }
            }
        }
        Column {
            WhatsAppButton(
                text = if (state.running == ReceiptTask.LINK) "Creando enlace…" else "Enviar enlace",
                loading = state.running == ReceiptTask.LINK,
                enabled = enabled,
                onClick = {
                    val number = whatsAppNumber(phone)
                    if (phone.isNotBlank() && number == null) showError = true else onSendLink(number, app)
                },
            )
            OptionHint("Abre el chat con un enlace para ver el PDF. Dura 90 días.")
        }
        Column {
            BendeyOutlinedButton(
                text = if (state.running == ReceiptTask.PDF) "Preparando PDF…" else "Adjuntar PDF",
                onClick = { onSendPdf(app) },
                enabled = enabled,
                fillWidth = true,
                icon = Icons.Default.AttachFile,
            )
            OptionHint("Envía el archivo. Eliges el contacto en WhatsApp.")
        }
    }
}

@Composable
private fun OptionLabel(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = BendeyColors.OnSurfaceVariant)

@Composable
private fun OptionHint(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = BendeyColors.OnSurfaceVariant,
    modifier = Modifier.padding(top = BendeySpacing.s4),
)
