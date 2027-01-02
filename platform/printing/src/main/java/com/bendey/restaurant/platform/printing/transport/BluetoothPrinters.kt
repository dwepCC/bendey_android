package com.bendey.restaurant.platform.printing.transport

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Timer
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.schedule

enum class BluetoothState { UNSUPPORTED, NO_PERMISSION, OFF, READY }

data class BluetoothDeviceInfo(
    val name: String,
    val address: String,
    /** False solo si se sabe que es otra cosa (audífonos, reloj, celular…). */
    val maybePrinter: Boolean = true,
)

private val PRINTER_NAME = Regex("""print|impres|\bpos|pos\b|thermal|\b(mtp|mpt|rpp|xp|tm|pt|bt|zj|gp|sp|bixolon|epson|xprinter)[-_ ]?\d*""", RegexOption.IGNORE_CASE)

/** Muchas impresoras económicas no dicen qué son: solo se descarta lo que se declara como otra cosa. */
internal fun maybePrinter(majorClass: Int?, name: String, lowEnergyOnly: Boolean = false): Boolean = when {
    // Mouse, teclados, lápices: no tienen la conexión clásica con la que se imprime.
    lowEnergyOnly -> false
    else -> when (majorClass) {
        null, BluetoothClass.Device.Major.IMAGING, BluetoothClass.Device.Major.MISC, BluetoothClass.Device.Major.UNCATEGORIZED -> true
        else -> PRINTER_NAME.containsMatchIn(name)
    }
}

/** Bluetooth de este equipo: qué hay vinculado, buscar y vincular impresoras, y mandarles el ticket. */
@Singleton
@SuppressLint("MissingPermission")
class BluetoothPrinters @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val pool = PrinterLinkPool(CoroutineScope(SupervisorJob() + Dispatchers.IO), open = ::openLink)

    private val _lastResult = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    /** Si la última impresión de cada dirección salió, desde que se abrió la aplicación. */
    val lastResult: StateFlow<Map<String, Boolean>> = _lastResult.asStateFlow()

    private val adapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Ver lo vinculado e imprimir: hasta Android 11 no pide permiso. */
    private fun canConnect() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || granted(Manifest.permission.BLUETOOTH_CONNECT)

    /** Buscar impresoras nuevas: hasta Android 11 el sistema pide la ubicación. */
    private fun canSearch() =
        granted(if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) Manifest.permission.ACCESS_FINE_LOCATION else Manifest.permission.BLUETOOTH_SCAN)

    fun state(): BluetoothState {
        val bluetooth = adapter ?: return BluetoothState.UNSUPPORTED
        return when {
            !canConnect() -> BluetoothState.NO_PERMISSION
            !bluetooth.isEnabled -> BluetoothState.OFF
            else -> BluetoothState.READY
        }
    }

    private fun BluetoothDevice.toInfo(knownName: String? = null): BluetoothDeviceInfo {
        val label = (knownName ?: name)?.trim().orEmpty()
        return BluetoothDeviceInfo(
            label.ifEmpty { "Dispositivo sin nombre" },
            address,
            maybePrinter(bluetoothClass?.majorDeviceClass, label, lowEnergyOnly = type == BluetoothDevice.DEVICE_TYPE_LE),
        )
    }

    suspend fun pairedDevices(): List<BluetoothDeviceInfo> = withContext(Dispatchers.IO) {
        if (state() != BluetoothState.READY) return@withContext emptyList()
        try {
            adapter?.bondedDevices.orEmpty().map { it.toInfo() }.sortedBy { it.name.lowercase() }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    /** Avisa cuando se prende o apaga el Bluetooth, o cambia lo vinculado. */
    fun changes(): Flow<Unit> = callbackFlow {
        val receiver = receiver { trySend(Unit) }
        register(receiver, BluetoothAdapter.ACTION_STATE_CHANGED, BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        awaitClose { context.unregisterReceiver(receiver) }
    }

    /** Dispositivos cercanos sin vincular. Termina sola a los 12 segundos, más o menos. */
    fun search(): Flow<BluetoothDeviceInfo> = callbackFlow {
        val bluetooth = adapter
        if (bluetooth == null || state() != BluetoothState.READY || !canSearch()) {
            close()
            return@callbackFlow
        }
        val receiver = receiver { intent ->
            if (intent.action == BluetoothAdapter.ACTION_DISCOVERY_FINISHED) {
                close()
                return@receiver
            }
            val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return@receiver
            val name = intent.getStringExtra(BluetoothDevice.EXTRA_NAME) ?: device.name
            if (!name.isNullOrBlank() && device.bondState != BluetoothDevice.BOND_BONDED) trySend(device.toInfo(name))
        }
        // Una búsqueda anterior que sigue abierta mandaría su «terminó» a esta.
        bluetooth.cancelDiscovery()
        delay(300)
        register(receiver, BluetoothDevice.ACTION_FOUND, BluetoothDevice.ACTION_NAME_CHANGED, BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        if (!bluetooth.startDiscovery()) close()
        awaitClose {
            context.unregisterReceiver(receiver)
            runCatching { bluetooth.cancelDiscovery() }
        }
    }

    /** Vincula y espera a que la persona confirme el código en el aviso de Android. */
    suspend fun pair(address: String): Boolean = withContext(Dispatchers.IO) {
        if (state() != BluetoothState.READY) return@withContext false
        val bluetooth = adapter ?: return@withContext false
        if (canSearch()) bluetooth.cancelDiscovery()
        // Lo que pasó antes de volver a vincularla ya no dice nada.
        _lastResult.update { it - address }
        val device = bluetooth.getRemoteDevice(address)
        if (device.bondState == BluetoothDevice.BOND_BONDED) return@withContext true
        if (!device.createBond()) return@withContext false
        withTimeoutOrNull(PAIR_TIMEOUT_MS) {
            var started = false
            var polls = 0
            while (true) {
                when (device.bondState) {
                    BluetoothDevice.BOND_BONDED -> return@withTimeoutOrNull true
                    BluetoothDevice.BOND_BONDING -> started = true
                    // Nunca empezó o se canceló.
                    else -> if (started || ++polls > 15) return@withTimeoutOrNull false
                }
                delay(300)
            }
            @Suppress("UNREACHABLE_CODE")
            false
        } ?: false
    }

    suspend fun print(payload: ByteArray, address: String): PrintResult = withContext(Dispatchers.IO) {
        try {
            pool.print(address, payload)
            _lastResult.update { it + (address to true) }
            PrintResult.Success
        } catch (e: PrinterLinkException) {
            _lastResult.update { it + (address to false) }
            PrintResult.Error(e.message.orEmpty(), e)
        }
    }

    private fun openLink(address: String, attempt: Int): PrinterLink {
        when (state()) {
            BluetoothState.UNSUPPORTED -> throw PrinterLinkException("este equipo no tiene Bluetooth", permanent = true)
            BluetoothState.NO_PERMISSION -> throw PrinterLinkException("falta permitir el Bluetooth en Ajustes, Impresoras", permanent = true)
            BluetoothState.OFF -> throw PrinterLinkException("el Bluetooth de este equipo está apagado", permanent = true)
            BluetoothState.READY -> Unit
        }
        val bluetooth = adapter ?: throw PrinterLinkException("este equipo no tiene Bluetooth", permanent = true)
        try {
            val device = bluetooth.getRemoteDevice(address)
            if (device.bondState != BluetoothDevice.BOND_BONDED) {
                throw PrinterLinkException("la impresora ya no está vinculada a este equipo", permanent = true)
            }
            // Buscar mientras se conecta hace fallar la conexión.
            if (canSearch()) bluetooth.cancelDiscovery()
            // Hay impresoras que solo aceptan la conexión simple: es el segundo intento.
            val socket = if (attempt == 0) {
                device.createRfcommSocketToServiceRecord(sppUuid)
            } else {
                device.createInsecureRfcommSocketToServiceRecord(sppUuid)
            }
            try {
                withDeadline(CONNECT_TIMEOUT_MS, onTimeout = { socket.closeQuietly() }) { socket.connect() }
            } catch (e: Exception) {
                socket.closeQuietly()
                throw e
            }
            return SocketLink(socket)
        } catch (e: PrinterLinkException) {
            throw e
        } catch (e: Exception) {
            throw PrinterLinkException("la impresora está apagada, lejos o en uso por otro equipo", e)
        }
    }

    private class SocketLink(private val socket: BluetoothSocket) : PrinterLink {
        override val isAlive: Boolean get() = socket.isConnected

        override fun write(bytes: ByteArray) {
            // Los sockets no tienen tiempo límite de escritura: cerrarlo destraba un write() colgado.
            val timedOut = AtomicBoolean(false)
            try {
                withDeadline(WRITE_TIMEOUT_MS, onTimeout = { timedOut.set(true); close() }) {
                    socket.outputStream.write(bytes)
                    socket.outputStream.flush()
                }
            } catch (e: Exception) {
                throw PrinterLinkException("se perdió la conexión con la impresora", e, mayHavePrinted = timedOut.get())
            }
        }

        override fun close() = socket.closeQuietly()
    }

    private fun receiver(onIntent: (Intent) -> Unit) = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onIntent(intent)
    }

    /** Son avisos que solo puede mandar el sistema; los manda el servicio de Bluetooth, por eso EXPORTED. */
    private fun register(receiver: BroadcastReceiver, vararg actions: String) {
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter().apply { actions.forEach(::addAction) }, ContextCompat.RECEIVER_EXPORTED,
        )
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 12_000L
        const val WRITE_TIMEOUT_MS = 15_000L
        const val PAIR_TIMEOUT_MS = 60_000L

        fun BluetoothSocket.closeQuietly() {
            runCatching { close() }
        }

        inline fun withDeadline(ms: Long, crossinline onTimeout: () -> Unit, block: () -> Unit) {
            val timer = Timer(true)
            timer.schedule(ms) { onTimeout() }
            try {
                block()
            } finally {
                timer.cancel()
            }
        }
    }
}
