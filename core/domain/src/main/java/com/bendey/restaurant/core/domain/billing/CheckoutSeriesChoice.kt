package com.bendey.restaurant.core.domain.billing

/**
 * Serie con la que se abre el cobro: la que ya estaba elegida en esta venta o, si no hay, la de
 * siempre. El tipo de comprobante sale SIEMPRE de la serie devuelta: guardarlos por separado hacía
 * que al reabrir el cobro se viera «Nota de venta» con la serie de una boleta.
 */
fun openingSeries(
    series: List<DocumentSeries>,
    currentId: Int?,
    default: DocumentSeries?,
): DocumentSeries? = series.firstOrNull { it.id == currentId } ?: default

/** Pone primero, dentro de su tipo de comprobante, las series que este equipo usó la última vez. */
fun preferSeries(series: List<DocumentSeries>, preferredIds: Set<Int>): List<DocumentSeries> =
    series.groupBy { normalizeDocTypeKey(it.docType) }
        .values
        .flatMap { sameType -> sameType.sortedByDescending { it.id in preferredIds } }
