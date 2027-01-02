package com.bendey.restaurant.core.domain.products

import com.bendey.restaurant.core.domain.catalog.ProductPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductFormRulesTest {
    @Test
    fun `un ingrediente sale de la carta y vuelve si deja de serlo`() {
        val insumo = ProductFormInput().withProductType(ProductType.INSUMO)
        assertFalse(insumo.availableForSale)
        assertFalse(insumo.menuChannelEnabled)
        val plato = insumo.withProductType(ProductType.COMERCIAL)
        assertTrue(plato.availableForSale)
        assertTrue(plato.menuChannelEnabled)
    }

    @Test
    fun `lo oculto a mano sigue oculto al cambiar entre tipos que se venden`() {
        val oculto = ProductFormInput(availableForSale = false, menuChannelEnabled = false)
        val conReceta = oculto.withProductType(ProductType.ELABORADO)
        assertFalse(conReceta.availableForSale)
        assertFalse(conReceta.menuChannelEnabled)
    }

    @Test
    fun `con receta no cuenta stock propio`() {
        assertFalse(ProductFormInput(manageStock = true).withProductType(ProductType.ELABORADO).manageStock)
    }

    @Test
    fun `tocar el mismo tipo no cambia nada`() {
        val visible = ProductFormInput(productType = ProductType.INSUMO, availableForSale = true)
        assertEquals(visible, visible.withProductType(ProductType.INSUMO))
    }

    @Test
    fun `solo el ingrediente puede ir sin precio de venta`() {
        assertEquals("0", ProductFormInput(productType = ProductType.INSUMO).withImpliedPrice().salePrice)
        assertEquals("3.5", ProductFormInput(productType = ProductType.INSUMO, salePrice = "3.5").withImpliedPrice().salePrice)
        assertEquals("", ProductFormInput().withImpliedPrice().salePrice)
    }

    @Test
    fun `quitar todos los tamanos deja de marcar variantes`() {
        val con = ProductFormInput().withPresentations(listOf(ProductPresentation(name = "Grande", salePrice = 25.9)))
        assertTrue(con.hasVariants)
        assertFalse(con.withPresentations(emptyList()).hasVariants)
        assertFalse(con.withPresentations(listOf(ProductPresentation(name = " ", salePrice = 0.0))).hasVariants)
    }

    @Test
    fun `los resumenes dicen como quedo cada seccion`() {
        assertEquals("Un solo precio", ProductFormInput().sizesSummary())
        assertEquals("No se cuenta", ProductFormInput().stockSummary())
        assertEquals("Se cuenta", ProductFormInput(manageStock = true).stockSummary())
        assertEquals("Se cuenta · avisa con menos de 5", ProductFormInput(manageStock = true, minStock = "5").stockSummary())
        assertEquals("Carta · Menú digital", ProductFormInput().visibilitySummary())
        assertEquals("No se muestra para vender", ProductFormInput(availableForSale = false, menuChannelEnabled = false).visibilitySummary())
    }
}
