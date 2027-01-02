package com.bendey.restaurant.core.domain.production

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RecipeRulesTest {
    private val names = mapOf(1 to "PAPA", 2 to "ACEITE")
    private fun error(vararg rows: Pair<Int?, String>) = recipeRowsError(rows.toList(), names::get)

    @Test
    fun acceptsACompleteRecipe() = assertNull(error(1 to "0,5", 2 to "1"))

    @Test
    fun saysWhatIsWrong() {
        assertNotNull(error())
        assertContains(error(1 to "1", null to "1").orEmpty(), "ingrediente 2")
        assertContains(error(1 to "0").orEmpty(), "PAPA")
        assertContains(error(1 to "1", 2 to "1", 1 to "2").orEmpty(), "«PAPA» está repetido")
    }
}
