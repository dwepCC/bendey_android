package com.bendey.restaurant.core.data.printer

import com.bendey.restaurant.core.data.printer.printserver.PrintDeliveryMode
import com.bendey.restaurant.core.data.printer.printserver.PrintServerSelection
import com.bendey.restaurant.platform.printing.escpos.ComandaComboDisplay
import com.bendey.restaurant.platform.printing.escpos.ComandaTextSize
import com.bendey.restaurant.platform.printing.escpos.LogoSize
import com.bendey.restaurant.platform.printing.escpos.PaperWidthMm
import com.bendey.restaurant.platform.printing.transport.PrinterConnectionType
import com.bendey.restaurant.platform.printing.transport.PrinterTarget

enum class PrinterSlot {
    COMANDAS,
    PRECUENTA,
    DOCUMENTOS,
}

data class PrinterSlotConfig(
    val connectionType: PrinterConnectionType = PrinterConnectionType.BLUETOOTH,
    val bluetoothAddress: String = "",
    val tcpHost: String = "",
    val tcpPort: Int = 9100,
    val paperWidth: PaperWidthMm = PaperWidthMm.W80,
) {
    fun toTarget(): PrinterTarget? = when (connectionType) {
        PrinterConnectionType.BLUETOOTH -> {
            if (bluetoothAddress.isBlank()) null
            else PrinterTarget(
                type = PrinterConnectionType.BLUETOOTH,
                bluetoothAddress = bluetoothAddress,
                paperWidth = paperWidth,
            )
        }
        PrinterConnectionType.TCP -> {
            if (tcpHost.isBlank()) null
            else PrinterTarget(
                type = PrinterConnectionType.TCP,
                tcpHost = tcpHost,
                tcpPort = tcpPort,
                paperWidth = paperWidth,
            )
        }
    }

    val isConfigured: Boolean get() = toTarget() != null
}

data class PrinterSettings(
    val comandas: PrinterSlotConfig = PrinterSlotConfig(),
    val comandasByArea: Map<String, PrinterSlotConfig> = emptyMap(),
    val precuenta: PrinterSlotConfig = PrinterSlotConfig(),
    val documentos: PrinterSlotConfig = PrinterSlotConfig(),
    val autoPrintComandas: Boolean = true,
    val autoPrintDocuments: Boolean = true,
    val comandaTextSize: ComandaTextSize = ComandaTextSize.DEFAULT,
    /**
     * Cómo se imprimen los combos en la comanda (ver [ComandaComboDisplay]). Solo afecta la
     * impresión directa; no toca la pantalla de cocina ni el carrito. Por defecto DETAILED.
     */
    val comandaComboDisplay: ComandaComboDisplay = ComandaComboDisplay.DETAILED,
    /** Tamaño del logo en comprobantes (documentos), ticket y PDF. */
    val documentLogoSize: LogoSize = LogoSize.MEDIUM,
    val deliveryMode: PrintDeliveryMode = PrintDeliveryMode.LOCAL,
    val printServer: PrintServerSelection? = null,
    /** Abrir la gaveta de caja tras imprimir un COMPROBANTE (no comandas ni precuenta). */
    val openCashDrawerOnDocument: Boolean = false,
    /**
     * Al anular una comanda ya impresa, imprimir la comanda de anulación en la impresora de su área
     * (solo impresión directa: en modo servidor decide el ajuste de la PC). Por defecto false.
     */
    val printVoidComandas: Boolean = false,
    /**
     * Áreas (clave normalizada) que NO imprimen su comanda automáticamente porque trabajan con pantalla.
     * Vale con impresora propia o con la por defecto; reimprimir a mano imprime igual. Solo impresión
     * directa: en modo servidor decide el ajuste de la PC. Vacío = todas imprimen.
     */
    val comandaAreasWithoutAutoPrint: Set<String> = emptySet(),
) {
    /** Lo que no tiene área sigue el ajuste general de auto-impresión. */
    fun isComandaAreaAutoPrintEnabled(areaKey: String?): Boolean {
        val key = areaKey?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return true
        return key !in comandaAreasWithoutAutoPrint
    }

    fun withComandaAreaAutoPrint(areaKey: String, enabled: Boolean): PrinterSettings {
        val key = areaKey.trim().lowercase()
        if (key.isBlank()) return this
        return copy(
            comandaAreasWithoutAutoPrint =
                if (enabled) comandaAreasWithoutAutoPrint - key else comandaAreasWithoutAutoPrint + key,
        )
    }

    fun targetFor(slot: PrinterSlot): PrinterTarget? = when (slot) {
        PrinterSlot.COMANDAS -> comandas.toTarget()
        PrinterSlot.PRECUENTA -> precuenta.toTarget()
        PrinterSlot.DOCUMENTOS -> documentos.toTarget()
    }

    fun targetForComandaArea(areaKey: String?): PrinterTarget? {
        val key = areaKey?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val config = if (key != null) comandasByArea[key] ?: comandas else comandas
        return config.toTarget() ?: comandas.toTarget()
    }

    fun configFor(slot: PrinterSlot): PrinterSlotConfig = when (slot) {
        PrinterSlot.COMANDAS -> comandas
        PrinterSlot.PRECUENTA -> precuenta
        PrinterSlot.DOCUMENTOS -> documentos
    }

    fun withSlot(slot: PrinterSlot, config: PrinterSlotConfig): PrinterSettings = when (slot) {
        PrinterSlot.COMANDAS -> copy(comandas = config)
        PrinterSlot.PRECUENTA -> copy(precuenta = config)
        PrinterSlot.DOCUMENTOS -> copy(documentos = config)
    }

    fun withComandaArea(areaKey: String, config: PrinterSlotConfig?): PrinterSettings {
        val key = areaKey.trim().lowercase()
        val updated = comandasByArea.toMutableMap()
        if (config == null || !config.isConfigured) {
            updated.remove(key)
        } else {
            updated[key] = config
        }
        return copy(comandasByArea = updated)
    }

    fun isComandaPrintReady(): Boolean = when (deliveryMode) {
        PrintDeliveryMode.SERVER -> printServer?.isReady() == true
        PrintDeliveryMode.LOCAL -> comandas.toTarget() != null
    }

    fun isDocumentPrintReady(): Boolean = when (deliveryMode) {
        PrintDeliveryMode.SERVER -> printServer?.isReady() == true
        PrintDeliveryMode.LOCAL ->
            targetFor(PrinterSlot.DOCUMENTOS) != null || targetFor(PrinterSlot.COMANDAS) != null
    }

    /**
     * Este equipo tiene al menos una impresora lista para imprimir (local o por servidor de
     * impresión). Alimenta el paso "Conecta tu impresora" del checklist de activación.
     */
    fun hasAnyPrinterConfigured(): Boolean =
        isComandaPrintReady() || isDocumentPrintReady() || precuenta.isConfigured
}

/** @deprecated Usar [PrinterSettings]; conservado para migración interna. */
data class SavedPrinterConfig(
    val connectionType: PrinterConnectionType = PrinterConnectionType.BLUETOOTH,
    val bluetoothAddress: String = "",
    val tcpHost: String = "",
    val tcpPort: Int = 9100,
    val paperWidth: PaperWidthMm = PaperWidthMm.W80,
    val autoPrintComandas: Boolean = true,
    val autoPrintDocuments: Boolean = true,
) {
    fun toSlotConfig() = PrinterSlotConfig(
        connectionType = connectionType,
        bluetoothAddress = bluetoothAddress,
        tcpHost = tcpHost,
        tcpPort = tcpPort,
        paperWidth = paperWidth,
    )

    fun toTarget(): PrinterTarget? = toSlotConfig().toTarget()
}
