package com.bendey.restaurant.feature.productos.reportes

import com.bendey.restaurant.core.domain.locale.Money

import android.content.Context
import com.bendey.restaurant.core.data.export.BendeyExportPaths
import com.bendey.restaurant.core.data.export.BendeyFileShareService
import com.bendey.restaurant.core.data.export.ExportShareResult
import com.bendey.restaurant.core.data.export.ReportCsvWriter
import com.bendey.restaurant.core.data.export.ReportPdfWriter
import com.bendey.restaurant.core.domain.inventory.StockMovementItem
import com.bendey.restaurant.core.domain.products.ProductReportItem
import com.bendey.restaurant.core.domain.sales.SalesByProductRow
import java.util.Locale

private fun fmt2(value: Double): String = String.format(Locale.US, "%.2f", value)

private fun fmtQty(value: Double): String = String.format(Locale.US, "%.3f", value)

internal fun movementTypeLabel(type: String): String = when (type.lowercase(Locale.ROOT)) {
    "in" -> "Entrada"
    "out" -> "Salida"
    "adjustment_in" -> "Ajuste (+)"
    "adjustment_out" -> "Ajuste (−)"
    "transfer" -> "Transferencia"
    else -> type
}

fun exportKardexCsv(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<StockMovementItem>,
    from: String,
    to: String,
): ExportShareResult = try {
    val data = mutableListOf<List<String>>()
    data += listOf("Fecha", "Código", "Producto", "Tipo", "Cantidad", "Saldo", "Sucursal", "Usuario", "Referencia", "Notas")
    rows.forEach { row ->
        data += listOf(
            row.createdAt,
            row.productCode.orEmpty(),
            row.productName.orEmpty(),
            movementTypeLabel(row.type),
            fmtQty(row.quantity),
            row.balance?.let { fmtQty(it) }.orEmpty(),
            row.branchName.orEmpty(),
            row.userName.orEmpty(),
            row.reference.orEmpty(),
            row.notes.orEmpty(),
        )
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/reporte-kardex-$from-$to.csv")
    ReportCsvWriter.write(file, data)
    fileShareService.shareFile(context, file, "text/csv", "Exportar kardex Excel")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportKardexPdf(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<StockMovementItem>,
    from: String,
    to: String,
): ExportShareResult = try {
    val title = "Reporte de kardex · $from — $to"
    val lines = rows.map { row ->
        "${row.createdAt.take(16)} | ${row.productCode.orEmpty().take(10)} | ${row.productName.orEmpty().take(18)} | ${movementTypeLabel(row.type)} | ${fmtQty(row.quantity)}"
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/reporte-kardex-$from-$to.pdf")
    ReportPdfWriter.writePortraitA4(file, title, lines)
    fileShareService.shareFile(context, file, "application/pdf", "Exportar kardex PDF")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportProductsReportCsv(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<ProductReportItem>,
): ExportShareResult = try {
    val data = mutableListOf<List<String>>()
    data += listOf("Código", "Nombre", "Categoría", "P. venta", "Stock mín.", "Stock total", "Activo")
    rows.forEach { row ->
        data += listOf(
            row.code,
            row.name,
            row.categoryName.orEmpty(),
            fmt2(row.salePrice),
            if (row.manageStock) fmtQty(row.minStock) else "—",
            if (row.manageStock) fmtQty(row.stockTotal) else "—",
            if (row.active) "Sí" else "No",
        )
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/reporte-productos.csv")
    ReportCsvWriter.write(file, data)
    fileShareService.shareFile(context, file, "text/csv", "Exportar productos Excel")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportProductsReportPdf(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<ProductReportItem>,
): ExportShareResult = try {
    val lines = rows.map { row ->
        "${row.code.take(12)} | ${row.name.take(22)} | ${row.categoryName.orEmpty().take(12)} | ${Money.format(row.salePrice)} | ${if (row.manageStock) fmtQty(row.stockTotal) else "—"}"
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/reporte-productos.pdf")
    ReportPdfWriter.writePortraitA4(file, "Reporte de productos", lines)
    fileShareService.shareFile(context, file, "application/pdf", "Exportar productos PDF")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportSalesByProductCsv(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<SalesByProductRow>,
    from: String,
    to: String,
): ExportShareResult = try {
    val data = mutableListOf<List<String>>()
    data += listOf("Categoría", "Código", "Producto", "Cantidad", "Total (${Money.symbol})", "Comprobantes")
    rows.forEach { row ->
        data += listOf(
            row.categoryName,
            row.productCode,
            row.productName,
            fmtQty(row.quantitySold),
            fmt2(row.totalAmount),
            row.salesCount.toString(),
        )
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/ventas-por-producto-$from-$to.csv")
    ReportCsvWriter.write(file, data)
    fileShareService.shareFile(context, file, "text/csv", "Exportar ventas Excel")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportSalesByProductPdf(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<SalesByProductRow>,
    from: String,
    to: String,
): ExportShareResult = try {
    val lines = rows.map { row ->
        "${row.productCode.take(10)} | ${row.productName.take(20)} | ${fmtQty(row.quantitySold)} | ${Money.format(row.totalAmount)}"
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/ventas-por-producto-$from-$to.pdf")
    ReportPdfWriter.writePortraitA4(file, "Ventas por producto · $from — $to", lines)
    fileShareService.shareFile(context, file, "application/pdf", "Exportar ventas PDF")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportValuationCsv(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<com.bendey.restaurant.core.domain.inventory.ValuationRow>,
    totalValue: Double,
): ExportShareResult = try {
    val data = mutableListOf<List<String>>()
    data += listOf("Código", "Producto", "Cantidad", "Costo promedio", "Valor", "Saldo negativo")
    rows.forEach { row ->
        data += listOf(row.code, row.name, fmtQty(row.quantity), fmt2(row.averageCost), fmt2(row.value), if (row.negative) "Sí" else "No")
    }
    data += listOf("", "TOTAL", "", "", fmt2(totalValue), "")
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/valorizacion-inventario.csv")
    ReportCsvWriter.write(file, data)
    fileShareService.shareFile(context, file, "text/csv", "Exportar valorización Excel")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportValuationPdf(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<com.bendey.restaurant.core.domain.inventory.ValuationRow>,
    totalValue: Double,
): ExportShareResult = try {
    val lines = rows.map { row ->
        "${row.code.take(10)} | ${row.name.take(22)} | ${fmtQty(row.quantity)} | ${Money.format(row.averageCost)} | ${Money.format(row.value)}" +
            if (row.negative) " | NEGATIVO" else ""
    } + "TOTAL VALORIZADO: ${Money.format(totalValue)}"
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/valorizacion-inventario.pdf")
    ReportPdfWriter.writePortraitA4(file, "Valorización de inventario", lines)
    fileShareService.shareFile(context, file, "application/pdf", "Exportar valorización PDF")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

private fun soldServiceLabel(row: com.bendey.restaurant.core.domain.sales.SoldExportRow): String =
    com.bendey.restaurant.core.domain.sales.SoldReportRules.serviceLabel(row.service, row.orderType, row.tableName)

/** Reportes → Vendidos: una fila por producto con los datos de su venta. */
fun exportSoldCsv(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<com.bendey.restaurant.core.domain.sales.SoldExportRow>,
    from: String,
    to: String,
): ExportShareResult = try {
    val rules = com.bendey.restaurant.core.domain.sales.SoldReportRules
    val time = com.bendey.restaurant.core.domain.time.TenantDateTime
    val data = mutableListOf<List<String>>()
    data += listOf(
        "Fecha", "Hora", "Comprobante", "Número", "Estado", "Atención", "Cobró", "Mozo", "Pagos",
        "Producto", "Cantidad", "P. unit.", "Total línea", "Total venta",
    )
    rows.forEach { r ->
        data += listOf(
            time.formatDateOrRaw(r.issueDate), time.formatTimeOrRaw(r.registeredAt), rules.docKindLabel(r.docKind), r.number,
            if (r.valid) "Válida" else "Anulada", soldServiceLabel(r), r.cashierName, r.waiterName.orEmpty(), r.payments,
            r.description, rules.qty(r.quantity), fmt2(r.unitPrice), fmt2(r.lineTotal), fmt2(r.saleTotal),
        )
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/productos-vendidos-$from-$to.csv")
    ReportCsvWriter.write(file, data)
    fileShareService.shareFile(context, file, "text/csv", "Exportar productos vendidos Excel")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

fun exportSoldPdf(
    context: Context,
    fileShareService: BendeyFileShareService,
    rows: List<com.bendey.restaurant.core.domain.sales.SoldExportRow>,
    from: String,
    to: String,
): ExportShareResult = try {
    val rules = com.bendey.restaurant.core.domain.sales.SoldReportRules
    val time = com.bendey.restaurant.core.domain.time.TenantDateTime
    val lines = rows.map { r ->
        "${time.formatTimeOrRaw(r.registeredAt)} | ${r.number}${if (r.valid) "" else " ANULADA"} | ${soldServiceLabel(r).take(14)} | " +
            "${r.cashierName.take(14)} | ${rules.qty(r.quantity)}× ${r.description.take(28)} | ${Money.format(r.lineTotal)}"
    }
    val file = BendeyExportPaths.exportFile(context, "${BendeyExportPaths.EXPORTS}/productos-vendidos-$from-$to.pdf")
    ReportPdfWriter.writePortraitA4(file, "Productos vendidos $from al $to", lines)
    fileShareService.shareFile(context, file, "application/pdf", "Exportar productos vendidos PDF")
} catch (e: Exception) {
    fileShareService.failureFrom(e)
}

/** Cantidad del kardex en pantalla: «1» y no «1.0»; con decimales solo si los tiene («0.25»). */
internal fun kardexQtyLabel(value: Double): String =
    if (value == kotlin.math.floor(value)) value.toLong().toString()
    else String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
