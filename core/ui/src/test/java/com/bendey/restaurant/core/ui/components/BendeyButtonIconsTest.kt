package com.bendey.restaurant.core.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Save
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BendeyButtonIconsTest {
    @Test
    fun `la misma accion lleva el mismo icono aunque cambie el texto`() {
        listOf("Guardar", "Guardar cambios", "Guardando…").forEach { assertEquals(Icons.Default.Save, buttonIconFor(it)) }
        listOf("Cobrar venta", "Cobrar S/ 2.50", "Cobrando…").forEach { assertEquals(Icons.Default.Payments, buttonIconFor(it)) }
        listOf("Enviar a cocina", "Enviando…").forEach { assertEquals(Icons.AutoMirrored.Filled.Send, buttonIconFor(it)) }
    }

    @Test
    fun `las frases ganan a su verbo`() {
        assertEquals(Icons.Default.Check, buttonIconFor("Cerrar mesa"))
        assertEquals(Icons.Default.Close, buttonIconFor("Cerrar"))
        assertEquals(Icons.Default.ExpandMore, buttonIconFor("Cargar más"))
    }

    @Test
    fun `un texto desconocido o que ya trae su signo queda sin icono`() {
        listOf("+ Cuenta", "− Gasto", "Dividir en partes iguales", "…", "").forEach { assertNull(buttonIconFor(it)) }
    }
}
