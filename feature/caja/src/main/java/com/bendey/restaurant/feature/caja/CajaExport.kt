package com.bendey.restaurant.feature.caja

import com.bendey.restaurant.core.domain.cash.activeMethodBalances
import com.bendey.restaurant.core.domain.cash.reportQuantity
import com.bendey.restaurant.core.domain.locale.Money

import android.content.Context
import com.bendey.restaurant.core.data.export.BendeyExportPaths
import com.bendey.restaurant.core.data.export.BendeyFileShareService
import com.bendey.restaurant.core.data.export.ExportShareResult
import com.bendey.restaurant.core.data.export.ReportCsvWriter
import com.bendey.restaurant.core.data.export.ReportPdfWriter
import com.bendey.restaurant.core.domain.cash.CashMovementReportRow
import com.bendey.restaurant.core.domain.cash.CashPaymentDetailRow
import com.bendey.restaurant.core.domain.cash.methodBalanceLines
import com.bendey.restaurant.core.domain.sales.salePaymentMethodLabelEs
import java.text.NumberFormat
import java.util.Locale

// Getter (no val): el país del tenant puede llegar después de cargar la clase.
private val currency: NumberFormat get() = Money.currencyFormat()

private fun fmt2(value: Double): String = String.format(Locale.US, "%.2f", value)

fun exportCashMovementsCsv(
    context: Context,
    fileShareService: BendeyFileShareService,
    cashRows: List<CashMovementReportRow>,
    electronicRows: List<CashPaymentDetailRow>,
    from: String,
    to: String,
): ExportShareResult {
    return try {
        val rows = mutableListOf<List<String>>()
        rows += listOf("Movimientos efectivo")
        rows += listOf("Fecha", "Tipo", "Comprobante", "Usuario", "Método", "Monto (${Money.symbol})")
        cashRows.forEach { row ->
            rows += listOf(
                row.date,
                cashMovementCategoryLabel(row.type),
                row.docNumber.ifBlank { cashMovementCategoryLabel(row.category.orEmpty()) },
                row.userName,
                salePaymentMethodLabelEs(row.paymentMethod),
                fmt2(row.amount),
            )
        }
        if (electronicRows.isNotEmpty()) {
            rows.add(emptyList())
            rows += listOf("Cobros electrónicos")
            rows += listOf("Fecha", "Venta", "Pedido", "Usuario", "Método", "Monto (${Money.symbol})")
            electronicRows.forEach { row ->
                rows += listOf(
                    row.date,
                    row.saleNumber,
                    row.orderCode,
                    row.userName.orEmpty(),
                    salePaymentMethodLabelEs(row.method),
                    fmt2(row.amount),
                )
            }
        }
        val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/movimientos-caja-$from-$to.csv")
        ReportCsvWriter.write(file, rows)
        fileShareService.shareFile(context, file, "text/csv", "Exportar movimientos Excel")
    } catch (e: Exception) {
        fileShareService.failureFrom(e)
    }
}

fun shareSessionReportPdf(
    context: Context,
    fileShareService: BendeyFileShareService,
    title: String,
    lines: List<String>,
): ExportShareResult {
    return try {
        val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/reporte-caja.pdf")
        ReportPdfWriter.writePortraitA4(file, title, lines)
        fileShareService.shareFile(context, file, "application/pdf", "Exportar reporte PDF")
    } catch (e: Exception) {
        fileShareService.failureFrom(e)
    }
}

fun shareArqueoPdf(
    context: Context,
    fileShareService: BendeyFileShareService,
    lines: List<String>,
): ExportShareResult {
    return try {
        val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/arqueo-caja.pdf")
        ReportPdfWriter.writePortraitA4(file, "Conteo de caja", lines)
        fileShareService.shareFile(context, file, "application/pdf", "Exportar conteo de caja en PDF")
    } catch (e: Exception) {
        fileShareService.failureFrom(e)
    }
}

fun formatSessionReportLines(
    report: com.bendey.restaurant.core.domain.cash.CashSessionReport,
    products: List<com.bendey.restaurant.core.domain.cash.CashSessionProductSold>,
    comboComponents: List<com.bendey.restaurant.core.domain.cash.CashSessionComboComponent> = emptyList(),
): List<String> {
    val session = report.session
    val lines = mutableListOf<String>()
    lines += "Reporte de caja N°${session.id}"
    session.branchName?.let { lines += it }
    session.openedAt?.let { lines += "Apertura: $it" }
    session.closedAt?.let { lines += "Cierre: $it" }
    lines += "Ventas netas: ${currency.format(report.totalNetSales)}"
    if (report.totalVoidedSales > 0) lines += "Ventas anuladas: ${currency.format(report.totalVoidedSales)}"
    lines += ""
    lines += "Efectivo en caja"
    lines += "Saldo de apertura: ${currency.format(session.openingBalance)}"
    lines += "+ Ingresos en efectivo: ${currency.format(report.totalIncome)}"
    lines += "- Gastos en efectivo: ${currency.format(report.totalExpense)}"
    lines += "= Efectivo esperado: ${currency.format(report.finalBalance)}"
    when (val outcome = com.bendey.restaurant.core.domain.cash.resolveCloseOutcome(
        closed = session.status == com.bendey.restaurant.core.domain.cash.CashSessionStatus.CLOSED,
        counted = session.counted,
        closingBalance = session.closingBalance,
        difference = session.difference,
        expected = report.finalBalance,
    )) {
        is com.bendey.restaurant.core.domain.cash.CashCloseOutcome.Counted -> {
            lines += "Contado al cerrar: ${currency.format(outcome.counted)}"
            val dif = outcome.difference
            lines += "Diferencia: ${if (dif >= 0) "+" else "-"}${currency.format(kotlin.math.abs(dif))}"
        }
        com.bendey.restaurant.core.domain.cash.CashCloseOutcome.NotCounted ->
            lines += com.bendey.restaurant.core.domain.copy.CashCopy.CLOSE_NOT_COUNTED
        com.bendey.restaurant.core.domain.cash.CashCloseOutcome.NotClosed -> Unit
    }
    if (report.salesByMethod.isNotEmpty()) {
        lines += ""
        lines += "Ventas por método"
        report.salesByMethod.forEach { row ->
            lines += "${salePaymentMethodLabelEs(row.method)}: ${currency.format(row.total)}"
        }
    }
    if (report.methodBalances.isEmpty() && report.nonCashByMethod.isNotEmpty()) {
        lines += ""
        lines += "Medios electrónicos (neto = ventas − compras − egresos)"
        report.nonCashByMethod.forEach { row ->
            lines += "${salePaymentMethodLabelEs(row.method)}: ${currency.format(row.total)}"
        }
    }
    if (activeMethodBalances(report.methodBalances).isNotEmpty()) {
        lines += ""
        lines += "Saldos por método de este cajero"
        lines += methodBalanceLines(activeMethodBalances(report.methodBalances)) { currency.format(it) }
    }
    if (products.isNotEmpty()) {
        lines += ""
        lines += "Productos vendidos"
        products.forEach { p ->
            lines += "${reportQuantity(p.quantity)} x ${p.description} · ${currency.format(p.total)}"
        }
    }
    // Sin importe: la plata de estos platos ya está contada en la línea del combo.
    if (comboComponents.isNotEmpty()) {
        lines += ""
        lines += "Platos de combos (ya incluidos en el precio del combo)"
        comboComponents.forEach { c ->
            lines += "${reportQuantity(c.quantity)} x ${c.description}"
        }
    }
    return lines
}
