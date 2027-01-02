package com.bendey.restaurant.core.data.printer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bendey.restaurant.core.data.onboarding.OnboardingTelemetry
import com.bendey.restaurant.core.data.printer.printserver.PrintDeliveryMode
import com.bendey.restaurant.core.data.printer.printserver.PrintServerSelection
import com.bendey.restaurant.platform.printing.escpos.ComandaComboDisplay
import com.bendey.restaurant.platform.printing.escpos.ComandaTextSize
import com.bendey.restaurant.platform.printing.escpos.LogoSize
import com.bendey.restaurant.platform.printing.escpos.PaperWidthMm
import com.bendey.restaurant.platform.printing.transport.PrinterConnectionType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.printerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bendey_printer_prefs",
)

@Singleton
class PrinterPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val onboardingTelemetry: OnboardingTelemetry,
) {
    private val dataStore = context.printerDataStore

    val settings: Flow<PrinterSettings> = dataStore.data.map { prefs -> prefs.toSettings() }

    /** Comandas slot — compatibilidad con servicios existentes. */
    val config: Flow<SavedPrinterConfig> = settings.map { it.toLegacyConfig() }

    /**
     * Si ESTE equipo tiene alguna impresora lista (local o por servidor de impresión). Es la señal
     * del paso "Conecta tu impresora" del checklist: la impresora es del equipo, no del tenant.
     */
    val hasConfiguredPrinter: Flow<Boolean> = settings.map { it.hasAnyPrinterConfigured() }.distinctUntilChanged()

    /**
     * Toda escritura de impresora pasa por aquí. La PRIMERA vez que el equipo queda con una
     * impresora lista, se reclama (dentro de la misma edición, así que es atómico) la marca
     * [Keys.PRINTER_EVENT_SENT] y se avisa al servidor en segundo plano. La marca es local al
     * equipo y no se limpia: no se repite el evento al reconfigurar. Un equipo que ya tenía
     * impresora antes de esta versión lo reportará al guardar por primera vez (el servidor ignora
     * duplicados por tenant).
     */
    private suspend fun editAndReportFirstPrinter(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        var firstPrinter = false
        dataStore.edit { prefs ->
            block(prefs)
            if (prefs[Keys.PRINTER_EVENT_SENT] != true && prefs.toSettings().hasAnyPrinterConfigured()) {
                prefs[Keys.PRINTER_EVENT_SENT] = true
                firstPrinter = true
            }
        }
        if (firstPrinter) onboardingTelemetry.reportPrinterConfigured()
    }

    suspend fun save(settings: PrinterSettings) {
        editAndReportFirstPrinter { prefs -> writeSettings(prefs, settings) }
    }

    /**
     * Cambia solo lo que toque [transform], partiendo de lo que hay guardado en ese momento. Es la forma
     * de guardar un ajuste suelto: con [save] hay que tener una copia completa al día y, si está vieja,
     * pisa los demás ajustes.
     */
    suspend fun update(transform: (PrinterSettings) -> PrinterSettings) {
        editAndReportFirstPrinter { prefs -> writeSettings(prefs, transform(prefs.toSettings())) }
    }

    private fun writeSettings(prefs: androidx.datastore.preferences.core.MutablePreferences, settings: PrinterSettings) {
        prefs[Keys.AUTO_PRINT] = settings.autoPrintComandas
        prefs[Keys.AUTO_PRINT_DOCS] = settings.autoPrintDocuments
        prefs[Keys.COMANDA_TEXT_SIZE] = when (settings.comandaTextSize) {
            ComandaTextSize.MEDIANO -> "mediano"
            ComandaTextSize.DEFAULT -> "default"
        }
        prefs[Keys.COMANDA_COMBO_DISPLAY] = when (settings.comandaComboDisplay) {
            ComandaComboDisplay.DETAILED -> "detailed"
            ComandaComboDisplay.GROUPED -> "grouped"
            ComandaComboDisplay.PRODUCTS -> "products"
        }
        prefs[Keys.OPEN_CASH_DRAWER_DOC] = settings.openCashDrawerOnDocument
        prefs[Keys.PRINT_VOID_COMANDAS] = settings.printVoidComandas
        prefs[Keys.COMANDA_AREAS_NO_AUTO_PRINT] = settings.comandaAreasWithoutAutoPrint
        prefs[Keys.DOCUMENT_LOGO_SIZE] = when (settings.documentLogoSize) {
            LogoSize.SMALL -> "small"
            LogoSize.MEDIUM -> "medium"
            LogoSize.LARGE -> "large"
        }
        writeSlot(prefs, PrinterSlot.COMANDAS, settings.comandas)
        writeSlot(prefs, PrinterSlot.PRECUENTA, settings.precuenta)
        writeSlot(prefs, PrinterSlot.DOCUMENTOS, settings.documentos)
        prefs[Keys.COMANDAS_BY_AREA] = encodeComandasByArea(settings.comandasByArea)
        prefs[Keys.DELIVERY_MODE] = when (settings.deliveryMode) {
            PrintDeliveryMode.SERVER -> "server"
            PrintDeliveryMode.LOCAL -> "local"
        }
        prefs[Keys.PRINT_SERVER_JSON] = settings.printServer?.let { encodePrintServer(it) }.orEmpty()
    }

    suspend fun saveDeliveryMode(mode: PrintDeliveryMode, server: PrintServerSelection? = null) {
        editAndReportFirstPrinter { prefs ->
            prefs[Keys.DELIVERY_MODE] = when (mode) {
                PrintDeliveryMode.SERVER -> "server"
                PrintDeliveryMode.LOCAL -> "local"
            }
            if (server != null) {
                prefs[Keys.PRINT_SERVER_JSON] = encodePrintServer(server)
            }
        }
    }

    suspend fun saveSlot(slot: PrinterSlot, config: PrinterSlotConfig) {
        editAndReportFirstPrinter { prefs ->
            writeSlot(prefs, slot, config)
        }
    }

    suspend fun save(settings: SavedPrinterConfig) {
        val slot = settings.toSlotConfig()
        save(
            PrinterSettings(
                comandas = slot,
                precuenta = slot,
                documentos = slot,
                autoPrintComandas = settings.autoPrintComandas,
                autoPrintDocuments = settings.autoPrintDocuments,
            ),
        )
    }

    private fun writeSlot(prefs: androidx.datastore.preferences.core.MutablePreferences, slot: PrinterSlot, config: PrinterSlotConfig) {
        val prefix = slot.keyPrefix
        prefs[stringPreferencesKey("${prefix}_connection")] = when (config.connectionType) {
            PrinterConnectionType.TCP -> "tcp"
            PrinterConnectionType.BLUETOOTH -> "bluetooth"
        }
        prefs[stringPreferencesKey("${prefix}_bt")] = config.bluetoothAddress
        prefs[stringPreferencesKey("${prefix}_tcp_host")] = config.tcpHost
        prefs[intPreferencesKey("${prefix}_tcp_port")] = config.tcpPort
        prefs[intPreferencesKey("${prefix}_paper_mm")] = config.paperWidth.mm
    }

    private fun Preferences.toSettings(): PrinterSettings {
        val legacy = readLegacySingleSlot()
        val hasMultiSlot = hasKey(stringPreferencesKey("${PrinterSlot.COMANDAS.keyPrefix}_connection")) ||
            hasKey(stringPreferencesKey("${PrinterSlot.PRECUENTA.keyPrefix}_connection")) ||
            hasKey(stringPreferencesKey("${PrinterSlot.DOCUMENTOS.keyPrefix}_connection"))

        val fallback = legacy ?: PrinterSlotConfig()
        return PrinterSettings(
            comandas = if (hasMultiSlot) readSlot(PrinterSlot.COMANDAS) else fallback,
            comandasByArea = decodeComandasByArea(this[Keys.COMANDAS_BY_AREA]),
            precuenta = if (hasMultiSlot) readSlot(PrinterSlot.PRECUENTA) else fallback,
            documentos = if (hasMultiSlot) readSlot(PrinterSlot.DOCUMENTOS) else fallback,
            autoPrintComandas = this[Keys.AUTO_PRINT] ?: true,
            autoPrintDocuments = this[Keys.AUTO_PRINT_DOCS] ?: true,
            comandaTextSize = when (this[Keys.COMANDA_TEXT_SIZE]) {
                "mediano" -> ComandaTextSize.MEDIANO
                else -> ComandaTextSize.DEFAULT
            },
            comandaComboDisplay = when (this[Keys.COMANDA_COMBO_DISPLAY]) {
                "grouped" -> ComandaComboDisplay.GROUPED
                "products" -> ComandaComboDisplay.PRODUCTS
                "detailed" -> ComandaComboDisplay.DETAILED
                // Sin la clave nueva: es un dispositivo que viene de la version del booleano. El
                // `true` de entonces es exactamente GROUPED, asi que se respeta lo que el local ya
                // tenia elegido en lugar de arrancar de cero.
                else -> if (this[Keys.COMANDA_GROUP_COMBOS_LEGACY] == true) {
                    ComandaComboDisplay.GROUPED
                } else {
                    ComandaComboDisplay.DETAILED
                }
            },
            openCashDrawerOnDocument = this[Keys.OPEN_CASH_DRAWER_DOC] ?: false,
            printVoidComandas = this[Keys.PRINT_VOID_COMANDAS] ?: false,
            comandaAreasWithoutAutoPrint = this[Keys.COMANDA_AREAS_NO_AUTO_PRINT] ?: emptySet(),
            documentLogoSize = when (this[Keys.DOCUMENT_LOGO_SIZE]) {
                "small" -> LogoSize.SMALL
                "large" -> LogoSize.LARGE
                else -> LogoSize.MEDIUM
            },
            deliveryMode = when (this[Keys.DELIVERY_MODE]) {
                "server" -> PrintDeliveryMode.SERVER
                else -> PrintDeliveryMode.LOCAL
            },
            printServer = decodePrintServer(this[Keys.PRINT_SERVER_JSON]),
        )
    }

    private fun Preferences.readSlot(slot: PrinterSlot): PrinterSlotConfig {
        val prefix = slot.keyPrefix
        return PrinterSlotConfig(
            connectionType = when (this[stringPreferencesKey("${prefix}_connection")]) {
                "tcp" -> PrinterConnectionType.TCP
                else -> PrinterConnectionType.BLUETOOTH
            },
            bluetoothAddress = this[stringPreferencesKey("${prefix}_bt")] ?: "",
            tcpHost = this[stringPreferencesKey("${prefix}_tcp_host")] ?: "",
            tcpPort = this[intPreferencesKey("${prefix}_tcp_port")] ?: 9100,
            paperWidth = PaperWidthMm.fromMm(this[intPreferencesKey("${prefix}_paper_mm")] ?: 80),
        )
    }

    private fun Preferences.readLegacySingleSlot(): PrinterSlotConfig? {
        val hasLegacy = hasKey(Keys.CONNECTION_TYPE) || hasKey(Keys.BT_ADDRESS)
        if (!hasLegacy) return null
        return PrinterSlotConfig(
            connectionType = when (this[Keys.CONNECTION_TYPE]) {
                "tcp" -> PrinterConnectionType.TCP
                else -> PrinterConnectionType.BLUETOOTH
            },
            bluetoothAddress = this[Keys.BT_ADDRESS] ?: "",
            tcpHost = this[Keys.TCP_HOST] ?: "",
            tcpPort = this[Keys.TCP_PORT] ?: 9100,
            paperWidth = PaperWidthMm.fromMm(this[Keys.PAPER_MM] ?: 80),
        )
    }

    private fun PrinterSettings.toLegacyConfig() = SavedPrinterConfig(
        connectionType = comandas.connectionType,
        bluetoothAddress = comandas.bluetoothAddress,
        tcpHost = comandas.tcpHost,
        tcpPort = comandas.tcpPort,
        paperWidth = comandas.paperWidth,
        autoPrintComandas = autoPrintComandas,
        autoPrintDocuments = autoPrintDocuments,
    )

    private val PrinterSlot.keyPrefix: String
        get() = when (this) {
            PrinterSlot.COMANDAS -> "comandas"
            PrinterSlot.PRECUENTA -> "precuenta"
            PrinterSlot.DOCUMENTOS -> "documentos"
        }

    private fun Preferences.hasKey(key: Preferences.Key<*>): Boolean = asMap().containsKey(key)

    private object Keys {
        val CONNECTION_TYPE = stringPreferencesKey("connection_type")
        val BT_ADDRESS = stringPreferencesKey("bt_address")
        val TCP_HOST = stringPreferencesKey("tcp_host")
        val TCP_PORT = intPreferencesKey("tcp_port")
        val PAPER_MM = intPreferencesKey("paper_mm")
        val AUTO_PRINT = booleanPreferencesKey("auto_print_comandas")
        val AUTO_PRINT_DOCS = booleanPreferencesKey("auto_print_documents")
        val COMANDAS_BY_AREA = stringPreferencesKey("comandas_by_area_json")
        val COMANDA_TEXT_SIZE = stringPreferencesKey("comanda_text_size")
        val COMANDA_COMBO_DISPLAY = stringPreferencesKey("comanda_combo_display")

        /**
         * Clave anterior, de cuando el ajuste era un booleano de dos estados. Se sigue LEYENDO para
         * no apagarle la agrupacion a quien ya la tenia puesta: sin esto, actualizar la app le
         * devuelve la comanda detallada sin aviso y el local se entera imprimiendo.
         *
         * No se escribe mas: en cuanto el usuario toca el ajuste queda [COMANDA_COMBO_DISPLAY], y
         * este valor pasa a ser inerte.
         */
        val COMANDA_GROUP_COMBOS_LEGACY = booleanPreferencesKey("comanda_group_combos")
        val OPEN_CASH_DRAWER_DOC = booleanPreferencesKey("open_cash_drawer_on_document")
        val PRINT_VOID_COMANDAS = booleanPreferencesKey("print_void_comandas")
        val COMANDA_AREAS_NO_AUTO_PRINT = stringSetPreferencesKey("comanda_areas_no_auto_print")
        val DOCUMENT_LOGO_SIZE = stringPreferencesKey("document_logo_size")
        val DELIVERY_MODE = stringPreferencesKey("print_delivery_mode")
        val PRINT_SERVER_JSON = stringPreferencesKey("print_server_json")

        /** El evento `printer_configured` ya se envió desde este equipo (ver [editAndReportFirstPrinter]). */
        val PRINTER_EVENT_SENT = booleanPreferencesKey("onboarding_printer_event_sent")
    }
}

@Serializable
private data class StoredPrintServer(
    val serverId: String = "",
    val displayName: String = "",
    val host: String = "",
    val port: Int = 19_280,
    val tenant: String = "",
    val branchName: String = "",
    val branchId: Int = 0,
    val hostname: String = "",
    val appVersion: String = "",
    val manualHost: String = "",
)

private fun encodePrintServer(server: PrintServerSelection): String =
    Json.encodeToString(
        StoredPrintServer(
            serverId = server.serverId,
            displayName = server.displayName,
            host = server.host,
            port = server.port,
            tenant = server.tenant,
            branchName = server.branchName,
            branchId = server.branchId,
            hostname = server.hostname,
            appVersion = server.appVersion,
            manualHost = server.manualHost,
        ),
    )

private fun decodePrintServer(json: String?): PrintServerSelection? {
    if (json.isNullOrBlank()) return null
    return try {
        val stored = Json.decodeFromString<StoredPrintServer>(json)
        PrintServerSelection(
            serverId = stored.serverId,
            displayName = stored.displayName,
            host = stored.host,
            port = stored.port,
            tenant = stored.tenant,
            branchName = stored.branchName,
            branchId = stored.branchId,
            hostname = stored.hostname,
            appVersion = stored.appVersion,
            manualHost = stored.manualHost,
        )
    } catch (_: Exception) {
        null
    }
}

@Serializable
private data class StoredSlotConfig(
    val connection: String = "bluetooth",
    val bt: String = "",
    val tcpHost: String = "",
    val tcpPort: Int = 9100,
    val paperMm: Int = 80,
)

private fun encodeComandasByArea(map: Map<String, PrinterSlotConfig>): String {
    if (map.isEmpty()) return ""
    val stored = map.mapValues { (_, cfg) ->
        StoredSlotConfig(
            connection = when (cfg.connectionType) {
                PrinterConnectionType.TCP -> "tcp"
                PrinterConnectionType.BLUETOOTH -> "bluetooth"
            },
            bt = cfg.bluetoothAddress,
            tcpHost = cfg.tcpHost,
            tcpPort = cfg.tcpPort,
            paperMm = cfg.paperWidth.mm,
        )
    }
    return Json.encodeToString(stored)
}

private fun decodeComandasByArea(json: String?): Map<String, PrinterSlotConfig> {
    if (json.isNullOrBlank()) return emptyMap()
    return try {
        Json.decodeFromString<Map<String, StoredSlotConfig>>(json).mapValues { (_, stored) ->
            PrinterSlotConfig(
                connectionType = when (stored.connection) {
                    "tcp" -> PrinterConnectionType.TCP
                    else -> PrinterConnectionType.BLUETOOTH
                },
                bluetoothAddress = stored.bt,
                tcpHost = stored.tcpHost,
                tcpPort = stored.tcpPort,
                paperWidth = PaperWidthMm.fromMm(stored.paperMm),
            )
        }
    } catch (_: Exception) {
        emptyMap()
    }
}
