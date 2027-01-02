package com.bendey.restaurant.platform.printing.transport

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PrinterLinkPoolTest {
    private val sent = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private var failOpens = 0
    private var permanent = false
    private var openTakesMs = 0L
    private var clock = 0L
    private val lastLink = mutableMapOf<String, FakeLink>()

    private inner class FakeLink(val address: String) : PrinterLink {
        override var isAlive = true
        var failWrite: PrinterLinkException? = null
        override fun write(bytes: ByteArray) {
            failWrite?.let { throw it }
            sent += "$address:${String(bytes)}"
        }
        override fun close() { isAlive = false }
    }

    private fun pool(idleMs: Long = 10_000) = PrinterLinkPool(
        CoroutineScope(Dispatchers.Default), idleMs = idleMs, retryDelayMs = 1, now = { clock },
    ) { address, attempt ->
        opened += "$address#$attempt"
        clock += openTakesMs
        if (failOpens-- > 0) throw PrinterLinkException("no", permanent = permanent)
        FakeLink(address).also { lastLink[address] = it }
    }

    private fun PrinterLinkPool.fails(address: String, text: String) = runBlocking {
        try {
            print(address, text.toByteArray())
            fail("debía fallar")
        } catch (_: PrinterLinkException) {
        }
    }

    @Test
    fun `cada ticket va a su impresora y la conexion se reutiliza`() = runBlocking {
        val pool = pool()
        pool.print("cocina", "1".toByteArray())
        pool.print("caja", "2".toByteArray())
        pool.print("cocina", "3".toByteArray())
        assertEquals(listOf("cocina:1", "caja:2", "cocina:3"), sent)
        assertEquals(listOf("cocina#0", "caja#0"), opened)
    }

    @Test
    fun `reintenta una vez y despues avisa`() = runBlocking {
        failOpens = 1
        pool().print("caja", "1".toByteArray())
        assertEquals(listOf("caja#0", "caja#1"), opened)
        opened.clear()
        failOpens = 9
        val pool = pool()
        pool.fails("caja", "2")
        // Recién falló: el siguiente ticket prueba una sola vez.
        pool.fails("caja", "3")
        assertEquals(listOf("caja#0", "caja#1", "caja#0"), opened)
        assertEquals(listOf("caja:1"), sent)
    }

    @Test
    fun `si la impresora no contesta avisa sin volver a esperar`() {
        failOpens = 9
        openTakesMs = 5_000
        pool().fails("caja", "1")
        assertEquals(listOf("caja#0"), opened)
    }

    @Test
    fun `sin permiso o sin vincular no insiste`() {
        failOpens = 9
        permanent = true
        pool().fails("caja", "1")
        assertEquals(listOf("caja#0"), opened)
    }

    @Test
    fun `si la conexion abierta se corto vuelve a conectar`() = runBlocking {
        val pool = pool()
        pool.print("caja", "1".toByteArray())
        lastLink.getValue("caja").failWrite = PrinterLinkException("cortada")
        pool.print("caja", "2".toByteArray())
        assertEquals(listOf("caja:1", "caja:2"), sent)
        assertEquals(2, opened.size)
    }

    @Test
    fun `si pudo salir una parte no duplica el ticket`() = runBlocking {
        val pool = pool()
        pool.print("caja", "1".toByteArray())
        lastLink.getValue("caja").failWrite = PrinterLinkException("colgada", mayHavePrinted = true)
        pool.fails("caja", "2")
        assertEquals(listOf("caja:1"), sent)
        assertEquals(1, opened.size)
    }

    @Test
    fun `suelta la impresora cuando queda sin uso`() = runBlocking {
        val pool = pool(idleMs = 50)
        pool.print("caja", "1".toByteArray())
        delay(400)
        assertFalse(lastLink.getValue("caja").isAlive)
        pool.print("caja", "2".toByteArray())
        assertEquals(2, opened.size)
    }

    @Test
    fun `separa impresoras de otros aparatos`() {
        assertTrue(maybePrinter(0x0600, "MTP-II"))
        assertTrue(maybePrinter(0x1F00, "Dispositivo raro"))
        assertTrue(maybePrinter(null, "x"))
        assertTrue(maybePrinter(0x0500, "Thermal Printer"))
        assertFalse(maybePrinter(0x0400, "Parlante JBL"))
        assertFalse(maybePrinter(0x0700, "Mi Band 7"))
        assertFalse(maybePrinter(null, "ewtto ET-N0538", lowEnergyOnly = true))
    }
}
