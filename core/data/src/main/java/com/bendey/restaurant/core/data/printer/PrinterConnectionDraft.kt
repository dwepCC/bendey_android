package com.bendey.restaurant.core.data.printer

import com.bendey.restaurant.platform.printing.escpos.PaperWidthMm
import com.bendey.restaurant.platform.printing.transport.PrinterConnectionType

/**
 * Lo que se está escribiendo en la pantalla de una impresora. Vive aparte de [PrinterSettings] para que
 * nada a medio llenar se guarde solo: se guarda con el botón, después de validarlo.
 *
 * [useMain] = no tiene impresora propia e imprime en la principal (comandas). La principal nunca lo usa.
 */
data class PrinterConnectionDraft(
    val useMain: Boolean = false,
    val connectionType: PrinterConnectionType = PrinterConnectionType.BLUETOOTH,
    val bluetoothAddress: String = "",
    val tcpHost: String = "",
    val tcpPort: String = DEFAULT_PORT.toString(),
    val paperWidth: PaperWidthMm = PaperWidthMm.W80,
) {
    /** Motivo por el que no se puede guardar, o null si está completo. */
    fun validationError(): String? = when {
        useMain -> null
        connectionType == PrinterConnectionType.BLUETOOTH ->
            if (bluetoothAddress.isBlank()) "Elige una impresora de la lista." else null
        tcpHost.isBlank() -> "Escribe la IP de la impresora."
        tcpHost.trim().any(Char::isWhitespace) -> "La IP no lleva espacios. Ejemplo: 192.168.1.50"
        (tcpPort.toIntOrNull() ?: 0) !in 1..65_535 -> "El puerto debe ser un número entre 1 y 65535. Lo normal es 9100."
        else -> null
    }

    /** Configuración a guardar. Con [useMain] queda vacía: así la impresión usa la principal. */
    fun toConfig(): PrinterSlotConfig =
        if (useMain) {
            PrinterSlotConfig()
        } else {
            PrinterSlotConfig(
                connectionType = connectionType,
                bluetoothAddress = bluetoothAddress,
                tcpHost = tcpHost.trim(),
                tcpPort = tcpPort.toIntOrNull() ?: DEFAULT_PORT,
                paperWidth = paperWidth,
            )
        }

    companion object {
        const val DEFAULT_PORT = 9100

        fun from(config: PrinterSlotConfig?, allowMain: Boolean): PrinterConnectionDraft {
            val c = config ?: PrinterSlotConfig()
            return PrinterConnectionDraft(
                useMain = allowMain && !c.isConfigured,
                connectionType = c.connectionType,
                bluetoothAddress = c.bluetoothAddress,
                // Versiones anteriores dejaban una IP de ejemplo guardada aunque la impresora no fuera de red.
                tcpHost = c.tcpHost.takeIf { c.connectionType == PrinterConnectionType.TCP }.orEmpty(),
                tcpPort = c.tcpPort.toString(),
                paperWidth = c.paperWidth,
            )
        }
    }
}
