package com.bendey.restaurant.core.data.receipt

import com.bendey.restaurant.core.domain.billing.SalePrintData
import com.bendey.restaurant.core.domain.billing.affectationTotalsRows
import com.bendey.restaurant.core.domain.billing.sriTicketLines
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.platform.printing.escpos.EscPosTextUtils
import com.bendey.restaurant.platform.printing.escpos.PaperWidthMm
import com.bendey.restaurant.platform.printing.escpos.SunatPrintUtils
import com.bendey.restaurant.platform.printing.escpos.columnsForPaper
import java.text.NumberFormat

internal enum class ReceiptTextAlign { LEFT, CENTER, RIGHT }

internal data class ReceiptTextLine(
    val text: String,
    val align: ReceiptTextAlign = ReceiptTextAlign.LEFT,
    val bold: Boolean = false,
    /** Va pegado al borde derecho, en el mismo renglón. */
    val trailing: String? = null,
)

/** Separador de borde a borde. */
internal const val RECEIPT_DIVIDER = "__LINE__"

/**
 * Label corto del Recargo al Consumo para el ticket: "RC 5%" con el porcentaje YA CONGELADO, o
 * [fallback] genérico si no se conoce la tasa (ticket viejo, antes de que el backend la expusiera).
 */
fun formatServiceChargeLabel(rate: Double, fallback: String = LabelKey.SERVICE_CHARGE.peruAs("Recargo Consumo")): String {
    if (rate <= 0) return fallback
    val trimmed = "%.2f".format(rate).trimEnd('0').trimEnd('.')
    return "${LabelKey.SERVICE_CHARGE.peruAs("RC")} $trimmed%"
}

/** Pie fiscal del ticket en Ecuador: ambiente, clave de acceso, dónde consultar y RUC del proveedor. Vacío en Perú. */
internal fun ecFiscalLines(data: SalePrintData): List<String> {
    val sri = sriTicketLines(data.accessKey, data.fiscalEnvironment)
    if (sri.isEmpty()) return emptyList()
    return sri + "Consulte en srienlinea.sri.gob.ec" + listOfNotNull(data.ec?.softwareProviderRuc?.let { "RUC Proveedor: $it" })
}

/** Líneas de ticket alineadas con [com.bendey.restaurant.platform.printing.escpos.DocumentLayoutBuilder]. */
internal object ReceiptTicketLayout {
    private val cols = columnsForPaper(PaperWidthMm.W80)

    fun build(data: SalePrintData, money: NumberFormat): List<ReceiptTextLine> {
        val lines = mutableListOf<ReceiptTextLine>()
        fun center(text: String, bold: Boolean = false) {
            lines += ReceiptTextLine(text, ReceiptTextAlign.CENTER, bold)
        }
        fun left(text: String, bold: Boolean = false) {
            lines += ReceiptTextLine(text, ReceiptTextAlign.LEFT, bold)
        }
        fun right(text: String, bold: Boolean = false) {
            lines += ReceiptTextLine(text, ReceiptTextAlign.RIGHT, bold)
        }
        fun divider() {
            lines += ReceiptTextLine(RECEIPT_DIVIDER)
        }
        fun wrapCenter(text: String, bold: Boolean = false) {
            EscPosTextUtils.wrapText(text, cols).forEach { center(it, bold) }
        }
        fun wrapLeft(text: String, bold: Boolean = false) {
            EscPosTextUtils.wrapText(text, cols).forEach { left(it, bold) }
        }

        wrapCenter(data.companyName.ifBlank { "EMPRESA" }, bold = true)
        data.companyLegalName?.takeIf { it.isNotBlank() }?.let { wrapCenter(it) }
        if (data.companyRuc.isNotBlank()) center("${LabelKey.TAX_ID.text}: ${data.companyRuc}")
        data.companyAddress?.takeIf { it.isNotBlank() }?.let { wrapCenter(it) }
        data.branchName?.takeIf { it.isNotBlank() }?.let { center(it) }
        data.companyPhone?.takeIf { it.isNotBlank() }?.let { center("Telf: $it") }
        data.companyEmail?.takeIf { it.isNotBlank() }?.let { center("Email: $it") }
        data.companyWebsite?.takeIf { it.isNotBlank() }?.let { center("Web: $it") }

        divider()
        wrapCenter(SunatPrintUtils.tipoComprobanteLabel(data.sunatCode, data.docType), bold = true)
        center(data.number, bold = true)
        divider()

        left("Fecha Emision: ${data.issueDate}")
        data.issueTime?.takeIf { it.isNotBlank() }?.let { left("Hora Emision: $it") }
        data.clientName?.takeIf { it.isNotBlank() }?.let { wrapLeft("Cliente: $it") }
        // Ecuador (print_data.ec): el consumidor final lleva su identificación del SRI, no el número interno.
        val clientDoc = if (data.ec != null) EcRideModel.buyerId(data) else data.clientDocNumber.orEmpty()
        if (clientDoc.isNotBlank()) left("Doc: $clientDoc")

        divider()
        lines += ReceiptTextLine("CANT  DESCRIPCION", trailing = "TOTAL")
        divider()

        data.items.forEach { item ->
            appendItemLines(item.quantity, item.description, item.totalBeforeDiscount, money).forEach { lines += it }
            // Lo mismo que el ticket impreso: presentación, extras y productos del combo.
            ReceiptModifierLines.of(item.modifiersJson) { money.format(it) }.forEach { detail ->
                EscPosTextUtils.wrapText(detail, cols - 3).forEach { left("   $it") }
            }
        }

        divider()
        // El descuento del cobro se reparte entre las líneas al guardar; al cliente se le muestra entero.
        val discount = data.items.sumOf { it.discountPaid }
        if (discount > 0.009) {
            right("Importe: ${money.format(data.items.sumOf { it.totalBeforeDiscount })}")
            right("Descuento: -${money.format(discount)}")
        }
        // Cada base por separado (Perú: gravada, exonerada, inafecta, exportación; Ecuador: tarifa por tarifa,
        // como el RIDE) y el impuesto. Sin desglose del backend (versión vieja), solo el impuesto, como antes.
        if (data.affectationTotals.isEmpty()) {
            if (data.taxAmount > 0) right("${LabelKey.TAX_NAME.text}: ${money.format(data.taxAmount)}")
        } else {
            affectationTotalsRows(data.affectationTotals, data.taxAmount, TenantLocaleHolder.current, data.ec).forEach {
                right("${it.label}: ${money.format(it.amount)}")
            }
        }
        // Recargo al Consumo: monto YA CALCULADO por el backend — nunca se recalcula acá. Se omite
        // si es 0 (sucursal sin RC), así el ticket no cambia en absoluto para quien no lo activó.
        if (data.serviceChargeAmount > 0) {
            right("${formatServiceChargeLabel(data.serviceChargeRate)}: ${money.format(data.serviceChargeAmount)}")
        }
        right("TOTAL A PAGAR: ${money.format(data.total)}", bold = true)

        data.legendText?.takeIf { it.isNotBlank() }?.let { legend ->
            divider()
            wrapLeft("Son: $legend")
        }

        if (data.payments.isNotEmpty()) {
            divider()
            left("Pagos:")
            data.payments.forEach { payment ->
                left("${payment.method}: ${money.format(payment.amount)}")
            }
        }

        val showQr = SunatPrintUtils.isElectronicSunatCode(data.sunatCode) &&
            !data.qrData.isNullOrBlank()
        if (showQr) {
            lines += ReceiptTextLine("__QR__")
            data.sunatHash?.takeIf { it.isNotBlank() }?.let { hash ->
                EscPosTextUtils.wrapText("Hash: $hash", cols).forEach { center(it) }
            }
            center("Representacion impresa CPE")
            center("Consulte en sunat.gob.pe")
        }
        // Ecuador: el SRI no usa QR; van el ambiente y la clave de acceso.
        val sri = ecFiscalLines(data)
        if (sri.isNotEmpty()) {
            divider()
            sri.forEach { line -> EscPosTextUtils.wrapText(line, cols).forEach { center(it) } }
        }

        left("")
        center("Gracias por su preferencia")
        if (data.showsBendeyBranding) center("Hecho con Bendey")
        left("")
        return lines
    }

    private fun appendItemLines(
        quantity: Double,
        description: String,
        total: Double,
        money: NumberFormat,
    ): List<ReceiptTextLine> {
        val qty = formatQty(quantity)
        val totalStr = money.format(total)
        val leftCols = cols - totalStr.length - 1
        val descWrapped = EscPosTextUtils.wrapText(
            description.trim(),
            maxOf(8, leftCols - (qty.length + 2)),
        )
        return listOf(ReceiptTextLine("${qty}x ${descWrapped.firstOrNull().orEmpty()}", trailing = totalStr)) +
            descWrapped.drop(1).map { ReceiptTextLine("   $it") }
    }

    private fun formatQty(qty: Double): String = qty.toString().replace(Regex("\\.0+$"), "")
}
