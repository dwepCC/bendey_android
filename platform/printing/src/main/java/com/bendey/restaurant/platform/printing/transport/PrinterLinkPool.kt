package com.bendey.restaurant.platform.printing.transport

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/** Falla de conexión con el motivo ya escrito para quien está en el local. */
internal class PrinterLinkException(
    message: String,
    cause: Throwable? = null,
    /** Pudo haber salido una parte del papel: no se reenvía solo, para no duplicar el ticket. */
    val mayHavePrinted: Boolean = false,
    /** Insistir no sirve (sin permiso, apagado, sin vincular). */
    val permanent: Boolean = false,
) : Exception(message, cause)

/** Una conexión abierta con una impresora. */
internal interface PrinterLink {
    val isAlive: Boolean
    fun write(bytes: ByteArray)
    fun close()
}

/**
 * Conexiones por dirección: cada ticket va a SU impresora y, si no hay conexión, se abre al imprimir.
 *
 * Una impresora Bluetooth atiende a un solo equipo a la vez, así que la conexión se suelta a los [idleMs]
 * sin uso: seguida sirve para varios tickets, y después otro equipo puede imprimir. Los tickets de una
 * misma impresora salen en orden; los de otra no esperan.
 */
internal class PrinterLinkPool(
    private val scope: CoroutineScope,
    private val idleMs: Long = 15_000,
    private val retryDelayMs: Long = 500,
    private val recentFailureMs: Long = 15_000,
    private val noAnswerMs: Long = 3_000,
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
    private val open: (address: String, attempt: Int) -> PrinterLink,
) {
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val links = ConcurrentHashMap<String, PrinterLink>()
    private val idleJobs = ConcurrentHashMap<String, Job>()
    private val failedAt = ConcurrentHashMap<String, Long>()

    private fun lockFor(address: String): Mutex = locks.getOrPut(address) { Mutex() }

    /** @throws PrinterLinkException con el motivo si no se pudo. */
    suspend fun print(address: String, bytes: ByteArray) = lockFor(address).withLock {
        idleJobs.remove(address)?.cancel()
        try {
            if (!printOnOpenLink(address, bytes)) {
                val link = connect(address)
                try {
                    link.write(bytes)
                } catch (e: PrinterLinkException) {
                    link.close()
                    throw e
                }
                links[address] = link
            }
            failedAt.remove(address)
            releaseWhenIdle(address)
        } catch (e: PrinterLinkException) {
            failedAt[address] = now()
            throw e
        }
    }

    /** False si no había conexión abierta o si la que había ya no servía. */
    private fun printOnOpenLink(address: String, bytes: ByteArray): Boolean {
        val link = links.remove(address) ?: return false
        if (!link.isAlive) {
            link.close()
            return false
        }
        return try {
            link.write(bytes)
            links[address] = link
            true
        } catch (e: PrinterLinkException) {
            link.close()
            if (e.mayHavePrinted) throw e
            false
        }
    }

    private suspend fun connect(address: String): PrinterLink {
        val startedAt = now()
        try {
            return open(address, 0)
        } catch (e: PrinterLinkException) {
            // Si no contestó (apagada o lejos) o acaba de fallar, insistir solo alarga la espera. Se reintenta
            // cuando la rechazó al instante: hay impresoras que solo aceptan el segundo modo de conexión.
            val noAnswer = now() - startedAt >= noAnswerMs
            val justFailed = failedAt[address]?.let { now() - it < recentFailureMs } == true
            if (e.permanent || noAnswer || justFailed) throw e
        }
        delay(retryDelayMs)
        return open(address, 1)
    }

    private fun releaseWhenIdle(address: String) {
        idleJobs[address] = scope.launch {
            delay(idleMs)
            lockFor(address).withLock { links.remove(address)?.close() }
        }
    }
}
