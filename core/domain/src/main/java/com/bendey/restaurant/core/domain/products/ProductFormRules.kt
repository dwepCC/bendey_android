package com.bendey.restaurant.core.domain.products

import com.bendey.restaurant.core.domain.catalog.ProductPresentation
import com.bendey.restaurant.core.domain.locale.Money
import com.bendey.restaurant.core.domain.locale.NumberText

/**
 * Cambia el tipo y lo que depende de él. Un ingrediente no se vende: sale de la carta, y vuelve a ella
 * si se cambia a un tipo que sí se vende (si no, quedaría escondido sin que nadie lo pidiera).
 */
fun ProductFormInput.withProductType(type: ProductType): ProductFormInput {
    val leavesIngredient = productType == ProductType.INSUMO && type != ProductType.INSUMO
    val becomesIngredient = type == ProductType.INSUMO && productType != ProductType.INSUMO
    return copy(
        productType = type,
        manageStock = if (type == ProductType.ELABORADO) false else manageStock,
        availableForSale = if (becomesIngredient) false else availableForSale || leavesIngredient,
        menuChannelEnabled = if (becomesIngredient) false else menuChannelEnabled || leavesIngredient,
    )
}

/** Un ingrediente no pide precio de venta: si no se escribió, va en cero. */
fun ProductFormInput.withImpliedPrice(): ProductFormInput =
    if (productType == ProductType.INSUMO && salePrice.isBlank()) copy(salePrice = "0") else this

fun ProductFormInput.withPresentations(list: List<ProductPresentation>): ProductFormInput =
    copy(presentations = list, hasVariants = list.any { it.name.isNotBlank() })

// Resúmenes de las secciones plegadas: dicen cómo quedó cada una sin tener que abrirla.

fun ProductFormInput.sizesSummary(): String =
    presentations.filter { it.name.isNotBlank() }
        .joinToString(" · ") { "${it.name.trim()} ${Money.format(it.salePrice)}" }
        .ifEmpty { "Un solo precio" }

fun ProductFormInput.stockSummary(): String = when {
    !manageStock -> "No se cuenta"
    else -> {
        val min = NumberText.parse(minStock) ?: 0.0
        if (min > 0) "Se cuenta · avisa con menos de ${NumberText.format(min)}" else "Se cuenta"
    }
}

fun ProductFormInput.visibilitySummary(): String =
    listOfNotNull("Carta".takeIf { availableForSale }, "Menú digital".takeIf { menuChannelEnabled })
        .joinToString(" · ")
        .ifEmpty { "No se muestra para vender" }
