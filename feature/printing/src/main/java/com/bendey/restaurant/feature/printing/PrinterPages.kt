package com.bendey.restaurant.feature.printing

import com.bendey.restaurant.core.data.printer.PrinterSettings
import com.bendey.restaurant.core.data.printer.PrinterSlot
import com.bendey.restaurant.core.data.printer.PrinterSlotConfig
import com.bendey.restaurant.core.data.printer.printserver.PrintDeliveryMode
import com.bendey.restaurant.core.ui.components.BendeySettingsTone
import com.bendey.restaurant.platform.printing.transport.PrinterConnectionType

/** Pantallas de Impresoras. «Atrás» siempre va a [parent]; en [Home] sale del módulo. */
sealed interface PrinterPage {
    data object Home : PrinterPage
    data object Mode : PrinterPage
    data object Comandas : PrinterPage
    data object ComandaDesign : PrinterPage
    data object Comprobantes : PrinterPage
    data class Printer(val slot: PrinterSlot) : PrinterPage
    data class Area(val key: String) : PrinterPage

    val parent: PrinterPage?
        get() = when (this) {
            Home -> null
            Mode, Comandas, Comprobantes -> Home
            ComandaDesign, is Area -> Comandas
            is Printer -> when (slot) {
                PrinterSlot.COMANDAS -> Comandas
                PrinterSlot.PRECUENTA -> Home
                PrinterSlot.DOCUMENTOS -> Comprobantes
            }
        }
}

/** Texto de estado de una fila y si está bien, falta algo o solo informa. */
data class PrinterStatus(val text: String, val tone: BendeySettingsTone)

private fun ok(text: String) = PrinterStatus(text, BendeySettingsTone.Ok)
private fun problem(text: String) = PrinterStatus(text, BendeySettingsTone.Problem)
private fun info(text: String) = PrinterStatus(text, BendeySettingsTone.Neutral)

/** «Impresora Cocina · Bluetooth · 80 mm». [deviceName] traduce la dirección Bluetooth al nombre emparejado. */
fun printerDescription(config: PrinterSlotConfig, deviceName: (String) -> String?): String {
    val printer = when (config.connectionType) {
        PrinterConnectionType.BLUETOOTH -> "${deviceName(config.bluetoothAddress) ?: config.bluetoothAddress} · Bluetooth"
        PrinterConnectionType.TCP -> "Red · ${config.tcpHost}"
    }
    return "$printer · ${config.paperWidth.mm} mm"
}

fun modeStatus(settings: PrinterSettings): PrinterStatus = when {
    settings.deliveryMode == PrintDeliveryMode.LOCAL -> info("Directo a la impresora")
    settings.printServer?.isReady() == true -> info("Por la computadora ${settings.printServer?.displayName.orEmpty()}".trim())
    else -> problem("Falta elegir la computadora")
}

/** Impresora de un tipo de ticket, contando que precuenta y comprobantes usan la principal si no tienen otra. */
fun slotStatus(settings: PrinterSettings, slot: PrinterSlot, deviceName: (String) -> String?): PrinterStatus {
    if (settings.deliveryMode == PrintDeliveryMode.SERVER) {
        return if (settings.printServer?.isReady() == true) ok("Imprime la computadora") else problem("Falta elegir la computadora")
    }
    val own = settings.configFor(slot)
    return when {
        own.isConfigured -> ok(printerDescription(own, deviceName))
        slot != PrinterSlot.COMANDAS && settings.comandas.isConfigured -> ok("Usa la impresora principal")
        else -> problem("Falta elegir la impresora")
    }
}

/** Impresora y, si corresponde, aviso de que no sale sola. */
fun comandasHomeStatus(settings: PrinterSettings, deviceName: (String) -> String?): PrinterStatus =
    withAutoPrint(slotStatus(settings, PrinterSlot.COMANDAS, deviceName), settings.autoPrintComandas)

fun comprobantesHomeStatus(settings: PrinterSettings, deviceName: (String) -> String?): PrinterStatus =
    withAutoPrint(slotStatus(settings, PrinterSlot.DOCUMENTOS, deviceName), settings.autoPrintDocuments)

private fun withAutoPrint(status: PrinterStatus, auto: Boolean): PrinterStatus =
    if (auto || status.tone == BendeySettingsTone.Problem) status
    else info("${status.text} · No imprime sola")

fun areaStatus(settings: PrinterSettings, areaKey: String, deviceName: (String) -> String?): PrinterStatus {
    val own = settings.comandasByArea[areaKey]
    return when {
        !settings.isComandaAreaAutoPrintEnabled(areaKey) -> info("No imprime, trabaja con pantalla")
        own?.isConfigured == true -> ok(printerDescription(own, deviceName))
        settings.comandas.isConfigured -> info("Impresora principal")
        else -> problem("Falta elegir la impresora")
    }
}
