package com.bendey.restaurant.platform.printing.transport

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Timer
import java.util.TimerTask
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidPrinterTransport @Inject constructor(
    private val bluetooth: BluetoothPrinters,
) : PrinterTransport {

    /**
     * Los sockets bloqueantes no exponen timeout de escritura en la API pública de
     * Android — solo de lectura/conexión. Si la impresora deja de aceptar datos a mitad de un
     * ticket grande (con logo), `write()` puede bloquear el hilo indefinidamente. Este watchdog
     * cierra el socket tras [WRITE_TIMEOUT_MS] si la escritura no terminó, lo que fuerza a que
     * `write()` lance una excepción en vez de colgarse para siempre.
     */
    private fun writeWatchdog(onTimeout: () -> Unit): Pair<Timer, AtomicBoolean> {
        val timedOut = AtomicBoolean(false)
        val timer = Timer(true).apply {
            schedule(
                object : TimerTask() {
                    override fun run() {
                        timedOut.set(true)
                        onTimeout()
                    }
                },
                WRITE_TIMEOUT_MS,
            )
        }
        return timer to timedOut
    }

    override suspend fun print(payload: ByteArray, target: PrinterTarget): PrintResult =
        withContext(Dispatchers.IO) {
            when (target.type) {
                PrinterConnectionType.BLUETOOTH -> bluetooth.print(payload, target.bluetoothAddress.orEmpty())
                PrinterConnectionType.TCP -> printTcp(payload, target.tcpHost.orEmpty(), target.tcpPort)
            }
        }

    private fun printTcp(bytes: ByteArray, host: String, port: Int): PrintResult {
        if (host.isBlank()) return PrintResult.Error("Host TCP vacío")
        val socket = Socket()
        val (watchdog, timedOut) = writeWatchdog {
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
        return try {
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            socket.getOutputStream().use { out ->
                out.write(bytes)
                out.flush()
            }
            PrintResult.Success
        } catch (e: Exception) {
            if (timedOut.get()) {
                PrintResult.Error("Tiempo de espera agotado enviando datos a la impresora")
            } else {
                PrintResult.Error("Error TCP: ${e.message}", e)
            }
        } finally {
            watchdog.cancel()
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 8_000
        const val WRITE_TIMEOUT_MS = 15_000L
    }
}
