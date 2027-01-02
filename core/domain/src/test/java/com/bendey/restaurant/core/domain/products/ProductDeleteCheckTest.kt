package com.bendey.restaurant.core.domain.products

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertNull

class ProductDeleteCheckTest {
    @Test
    fun freeProductCanBeDeleted() = assertNull(ProductDeleteCheck().blockedMessage())

    @Test
    fun namesWhereItIsUsed() {
        val message = ProductDeleteCheck(listOf("A", "B", "C", "D"), listOf("LOMO")).blockedMessage().orEmpty()
        assertContains(message, "Combos: A, B, C y 1 más")
        assertContains(message, "Recetas: LOMO")
    }
}
