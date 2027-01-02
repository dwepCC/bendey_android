package com.bendey.restaurant.feature.printing

import kotlinx.coroutines.Job
import com.bendey.restaurant.platform.printing.transport.BluetoothState
import com.bendey.restaurant.platform.printing.transport.BluetoothPrinters
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bendey.restaurant.core.data.kitchen.areaTicketLabel
import com.bendey.restaurant.core.data.printer.PrinterConnectionDraft
import com.bendey.restaurant.core.data.printer.PrinterPreferencesStore
import com.bendey.restaurant.core.data.printer.PrinterSettings
import com.bendey.restaurant.core.data.printer.PrinterSlot
import com.bendey.restaurant.core.data.printer.printserver.DiscoveredPrintServer
import com.bendey.restaurant.core.data.printer.printserver.PrintDeliveryMode
import com.bendey.restaurant.core.data.printer.printserver.PrintServerClient
import com.bendey.restaurant.core.data.printer.printserver.PrintServerConnectionManager
import com.bendey.restaurant.core.data.printer.printserver.PrintServerDiscovery
import com.bendey.restaurant.core.data.printer.printserver.PrintServerSelection
import com.bendey.restaurant.core.data.printer.printserver.RemotePrintResult
import com.bendey.restaurant.core.data.printer.printserver.manualPrintServerSelection
import com.bendey.restaurant.core.data.printer.printserver.toPrintOutcome
import com.bendey.restaurant.core.data.printer.toPrintOutcome
import com.bendey.restaurant.core.domain.catalog.PreparationAreaItem
import com.bendey.restaurant.core.domain.catalog.PreparationAreasRepository
import com.bendey.restaurant.core.domain.catalog.preparationAreaDisplayLabel
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.domain.print.PrintOutcome
import com.bendey.restaurant.platform.printing.escpos.ComandaComboDisplay
import com.bendey.restaurant.platform.printing.escpos.ComandaItem
import com.bendey.restaurant.platform.printing.escpos.ComandaPrintInput
import com.bendey.restaurant.platform.printing.escpos.ComandaTextSize
import com.bendey.restaurant.platform.printing.escpos.DocumentPrintInput
import com.bendey.restaurant.platform.printing.escpos.DocumentPrintLine
import com.bendey.restaurant.platform.printing.escpos.DocumentPrintPayment
import com.bendey.restaurant.platform.printing.escpos.LogoSize
import com.bendey.restaurant.platform.printing.escpos.PrecuentaItem
import com.bendey.restaurant.platform.printing.escpos.PrecuentaPrintInput
import com.bendey.restaurant.platform.printing.transport.BluetoothDeviceInfo
import com.bendey.restaurant.platform.printing.transport.PrintResult
import com.bendey.restaurant.platform.printing.transport.PrinterRepository
import com.bendey.restaurant.platform.printing.transport.PrinterTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Resultado de la última acción, para mostrarlo junto a los botones. */
data class PrinterMessage(val text: String, val isError: Boolean = false)

data class PrinterTestUiState(
    val page: PrinterPage = PrinterPage.Home,
    /** Lo guardado en este equipo. La pantalla nunca guarda una copia propia. */
    val settings: PrinterSettings = PrinterSettings(),
    val loaded: Boolean = false,
    /** Impresora que se está editando, solo en las pantallas que tienen formulario de conexión. */
    val draft: PrinterConnectionDraft? = null,
    val savedDraft: PrinterConnectionDraft? = null,
    val confirmDiscard: Boolean = false,
    val areas: List<PreparationAreaItem> = emptyList(),
    val areasLoading: Boolean = true,
    val areasFailed: Boolean = false,
    val bluetooth: BluetoothState = BluetoothState.NO_PERMISSION,
    val pairedDevices: List<BluetoothDeviceInfo> = emptyList(),
    /** Dirección → si su última impresión salió. */
    val lastPrint: Map<String, Boolean> = emptyMap(),
    val searchingPrinters: Boolean = false,
    /** Ya se buscó al menos una vez en esta pantalla. */
    val searchedPrinters: Boolean = false,
    val foundPrinters: List<BluetoothDeviceInfo> = emptyList(),
    /** Dirección de la impresora que se está vinculando. */
    val pairing: String? = null,
    val discoveredServers: List<DiscoveredPrintServer> = emptyList(),
    val scanning: Boolean = false,
    /** IP escrita a mano para la computadora; se guarda con el botón. */
    val serverHost: String = "",
    val busy: Boolean = false,
    val message: PrinterMessage? = null,
) {
    val hasUnsavedPrinter: Boolean get() = draft != null && draft != savedDraft

    fun deviceName(address: String): String? = pairedDevices.firstOrNull { it.address == address }?.name
}

/**
 * Impresoras de ESTE equipo (nada de esto va al servidor). Los interruptores y opciones se guardan al
 * tocarlos, uno por uno, sobre lo que haya guardado; la conexión se edita en un borrador y se guarda con
 * el botón, para no dejar una impresora a medio escribir.
 */
@HiltViewModel
class PrinterTestViewModel @Inject constructor(
    private val printerRepository: PrinterRepository,
    private val bluetoothPrinters: BluetoothPrinters,
    private val printerPreferencesStore: PrinterPreferencesStore,
    private val preparationAreasRepository: PreparationAreasRepository,
    private val printServerDiscovery: PrintServerDiscovery,
    private val printServerClient: PrintServerClient,
    private val printServerConnectionManager: PrintServerConnectionManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PrinterTestUiState())
    val uiState: StateFlow<PrinterTestUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            printerPreferencesStore.settings.collect { settings ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        loaded = true,
                        serverHost = if (it.loaded) it.serverHost else settings.printServer?.manualHost.orEmpty(),
                    )
                }
            }
        }
        loadAreas()
        refreshBluetooth()
        viewModelScope.launch { bluetoothPrinters.changes().collect { refreshBluetooth() } }
        viewModelScope.launch {
            bluetoothPrinters.lastResult.collect { results -> _uiState.update { it.copy(lastPrint = results) } }
        }
    }

    // ── Navegación ──────────────────────────────────────────────────────────────

    fun open(page: PrinterPage) {
        searchJob?.cancel()
        _uiState.update { state ->
            val draft = draftFor(page, state.settings)
            state.copy(
                page = page, draft = draft, savedDraft = draft, message = null, confirmDiscard = false,
                searchingPrinters = false, searchedPrinters = false, foundPrinters = emptyList(),
            )
        }
    }

    /** Devuelve false cuando ya no hay a dónde volver dentro de Impresoras. */
    fun back(): Boolean {
        val state = _uiState.value
        val parent = state.page.parent ?: return false
        if (state.hasUnsavedPrinter) _uiState.update { it.copy(confirmDiscard = true) } else open(parent)
        return true
    }

    fun keepEditing() = _uiState.update { it.copy(confirmDiscard = false) }

    fun discardAndBack() = open(_uiState.value.page.parent ?: PrinterPage.Home)

    private fun draftFor(page: PrinterPage, settings: PrinterSettings): PrinterConnectionDraft? = when (page) {
        is PrinterPage.Printer ->
            PrinterConnectionDraft.from(settings.configFor(page.slot), allowMain = page.slot != PrinterSlot.COMANDAS)
        is PrinterPage.Area -> PrinterConnectionDraft.from(settings.comandasByArea[page.key], allowMain = true)
        else -> null
    }

    // ── Ajustes que se guardan al tocarlos ──────────────────────────────────────

    private fun change(transform: (PrinterSettings) -> PrinterSettings) {
        viewModelScope.launch { printerPreferencesStore.update(transform) }
    }

    fun setAutoPrintComandas(enabled: Boolean) = change { it.copy(autoPrintComandas = enabled) }
    fun setAutoPrintDocuments(enabled: Boolean) = change { it.copy(autoPrintDocuments = enabled) }
    fun setComandaTextSize(size: ComandaTextSize) = change { it.copy(comandaTextSize = size) }
    fun setComandaComboDisplay(display: ComandaComboDisplay) = change { it.copy(comandaComboDisplay = display) }
    fun setOpenCashDrawerOnDocument(enabled: Boolean) = change { it.copy(openCashDrawerOnDocument = enabled) }
    fun setPrintVoidComandas(enabled: Boolean) = change { it.copy(printVoidComandas = enabled) }
    fun setDocumentLogoSize(size: LogoSize) = change { it.copy(documentLogoSize = size) }
    fun setComandaAreaAutoPrint(areaKey: String, enabled: Boolean) = change { it.withComandaAreaAutoPrint(areaKey, enabled) }

    fun setDeliveryMode(mode: PrintDeliveryMode) {
        _uiState.update { it.copy(message = null) }
        change { it.copy(deliveryMode = mode) }
    }

    // ── Conexión de una impresora ───────────────────────────────────────────────

    fun editDraft(transform: (PrinterConnectionDraft) -> PrinterConnectionDraft) {
        _uiState.update { it.copy(draft = it.draft?.let(transform), message = null) }
    }

    fun refreshBluetooth() {
        viewModelScope.launch {
            val status = bluetoothPrinters.state()
            val devices = bluetoothPrinters.pairedDevices()
            _uiState.update { state ->
                state.copy(
                    bluetooth = status,
                    pairedDevices = devices,
                    foundPrinters = state.foundPrinters.filter { found -> devices.none { it.address == found.address } },
                )
            }
        }
    }

    private var searchJob: Job? = null

    /** Busca impresoras cerca que todavía no están vinculadas a este equipo. */
    fun searchPrinters() {
        searchJob?.cancel()
        _uiState.update { it.copy(searchingPrinters = true, searchedPrinters = true, foundPrinters = emptyList(), message = null) }
        searchJob = viewModelScope.launch {
            bluetoothPrinters.search().collect { device ->
                if (!device.maybePrinter) return@collect
                _uiState.update { state ->
                    state.copy(foundPrinters = state.foundPrinters.filterNot { it.address == device.address } + device)
                }
            }
            _uiState.update { it.copy(searchingPrinters = false) }
        }
    }

    /** Vincula la impresora y la deja elegida; falta guardarla y probarla. */
    fun pairPrinter(device: BluetoothDeviceInfo) {
        if (_uiState.value.pairing != null) return
        searchJob?.cancel()
        _uiState.update { it.copy(pairing = device.address, searchingPrinters = false, message = null) }
        viewModelScope.launch {
            val paired = bluetoothPrinters.pair(device.address)
            _uiState.update {
                it.copy(
                    pairing = null,
                    // Ya la encontró: la búsqueda vuelve a quedar plegada.
                    searchedPrinters = it.searchedPrinters && !paired,
                    foundPrinters = if (paired) emptyList() else it.foundPrinters,
                    draft = if (paired) it.draft?.copy(bluetoothAddress = device.address) else it.draft,
                    message = if (paired) {
                        PrinterMessage("${device.name} ya está vinculada. Toca «Guardar y probar».")
                    } else {
                        PrinterMessage("No se pudo vincular. Revisa el código y que la impresora esté encendida.", isError = true)
                    },
                )
            }
            refreshBluetooth()
        }
    }

    fun savePrinter(andTest: Boolean) {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.busy) return
        draft.validationError()?.let { error ->
            _uiState.update { it.copy(message = PrinterMessage(error, isError = true)) }
            return
        }
        val page = state.page
        runBusy {
            printerPreferencesStore.update { settings ->
                when (page) {
                    is PrinterPage.Printer -> settings.withSlot(page.slot, draft.toConfig())
                    is PrinterPage.Area -> settings.withComandaArea(page.key, draft.toConfig())
                    else -> settings
                }
            }
            _uiState.update { it.copy(savedDraft = draft) }
            if (!andTest) return@runBusy PrinterMessage("Guardado.")
            when (val error = printSampleFor(page)) {
                null -> PrinterMessage("Guardado. Revisa que haya salido la prueba.")
                else -> PrinterMessage("Se guardó. $error", isError = true)
            }
        }
    }

    // ── Áreas de preparación ────────────────────────────────────────────────────

    fun loadAreas() {
        _uiState.update { it.copy(areasLoading = true, areasFailed = false) }
        viewModelScope.launch {
            val result = preparationAreasRepository.listPreparationAreas(activeOnly = true)
            _uiState.update {
                when (result) {
                    is AppResult.Success -> it.copy(areas = result.data, areasLoading = false)
                    else -> it.copy(areasLoading = false, areasFailed = true)
                }
            }
        }
    }

    // ── Computadora que imprime ─────────────────────────────────────────────────

    fun setServerHost(host: String) = _uiState.update { it.copy(serverHost = host, message = null) }

    fun scanPrintServers() {
        if (_uiState.value.scanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(scanning = true, message = null) }
            val found = printServerDiscovery.discover()
            _uiState.update {
                it.copy(
                    scanning = false,
                    discoveredServers = found,
                    message = if (found.isEmpty()) {
                        PrinterMessage(
                            "No se encontró ninguna. Revisa que esté encendida, con Bendey Resto abierto y en la misma red wifi. También puedes escribir su IP.",
                            isError = true,
                        )
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun selectPrintServer(server: DiscoveredPrintServer) {
        // Sin IP escrita a mano: si quedaba una anterior, mandaba esa y no la computadora elegida.
        _uiState.update { it.copy(serverHost = "", message = null) }
        change {
            it.copy(
                deliveryMode = PrintDeliveryMode.SERVER,
                printServer = PrintServerSelection(
                    serverId = server.serverId,
                    displayName = server.displayName,
                    host = server.host,
                    port = server.port,
                    tenant = server.tenant,
                    branchName = server.branchName,
                    branchId = server.branchId,
                    hostname = server.hostname,
                    appVersion = server.appVersion,
                ),
            )
        }
    }

    /** Guarda la IP escrita (si hay) y manda una prueba a la computadora. */
    fun saveAndTestServer() {
        if (_uiState.value.busy) return
        val typed = _uiState.value.serverHost.trim()
        val manual = manualPrintServerSelection(typed)
        if (typed.isNotBlank() && manual == null) {
            _uiState.update { it.copy(message = PrinterMessage("Revisa la IP. Ejemplo: 192.168.1.20", isError = true)) }
            return
        }
        runBusy {
            if (manual != null) {
                printerPreferencesStore.update { settings ->
                    val current = settings.printServer
                    // La misma IP de la computadora ya elegida no le quita el nombre ni la sucursal.
                    val same = current != null && current.resolvedHost() == manual.host
                    settings.copy(
                        deliveryMode = PrintDeliveryMode.SERVER,
                        printServer = if (same) current?.copy(manualHost = manual.host, port = manual.port) else manual,
                    )
                }
            }
            when (val error = printSampleFor(PrinterPage.Mode)) {
                null -> PrinterMessage("Prueba enviada. Revisa que haya salido.")
                else -> PrinterMessage(error, isError = true)
            }
        }
    }

    // ── Pruebas ─────────────────────────────────────────────────────────────────

    /** Prueba con lo que ya está guardado. */
    fun printSample() {
        val page = _uiState.value.page
        if (_uiState.value.busy) return
        runBusy {
            when (val error = printSampleFor(page)) {
                null -> PrinterMessage("Prueba enviada. Revisa que haya salido.")
                else -> PrinterMessage(error, isError = true)
            }
        }
    }

    private fun runBusy(block: suspend () -> PrinterMessage) {
        _uiState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            val message = block()
            _uiState.update { it.copy(busy = false, message = message) }
        }
    }

    /** Manda la prueba de esa pantalla. Devuelve el motivo si no se pudo, o null si salió. */
    private suspend fun printSampleFor(page: PrinterPage): String? {
        val settings = printerPreferencesStore.settings.first()
        val slot = when (page) {
            is PrinterPage.Printer -> page.slot
            PrinterPage.Comprobantes -> PrinterSlot.DOCUMENTOS
            else -> PrinterSlot.COMANDAS
        }
        if (settings.deliveryMode == PrintDeliveryMode.SERVER) return printRemoteSample(settings, slot)

        val areaKey = (page as? PrinterPage.Area)?.key
        val target = (if (areaKey != null) settings.targetForComandaArea(areaKey) else settings.targetFor(slot))
            ?: settings.targetFor(PrinterSlot.COMANDAS)
            ?: return "Primero elige la impresora principal, en Comandas."

        val result = when (slot) {
            PrinterSlot.COMANDAS -> printerRepository.printComanda(target, comandaSample(settings, areaKey))
            PrinterSlot.PRECUENTA -> printerRepository.printPrecuenta(target, PRECUENTA_SAMPLE)
            PrinterSlot.DOCUMENTOS -> printerRepository.printDocument(target, documentSample())
        }
        return (result as? PrintResult.Error)?.toPrintOutcome()?.message
    }

    private suspend fun printRemoteSample(settings: PrinterSettings, slot: PrinterSlot): String? {
        val server = settings.printServer?.takeIf { it.isReady() }
            ?: return "Primero elige la computadora que imprime."
        if (!printServerConnectionManager.ping(server)) return PrintOutcome.ServerUnreachable.message
        val kind = when (slot) {
            PrinterSlot.COMANDAS -> "comandas"
            PrinterSlot.PRECUENTA -> "precuenta"
            PrinterSlot.DOCUMENTOS -> "documentos"
        }
        return (printServerClient.printTest(server, kind) as? RemotePrintResult.Error)?.toPrintOutcome()?.message
    }

    private fun comandaSample(settings: PrinterSettings, areaKey: String?): ComandaPrintInput =
        if (areaKey != null) {
            ComandaPrintInput(
                tableName = areaTicketLabel("Mesa 05", areaKey),
                orderNumber = 42,
                waiterName = "Maria Lopez",
                items = listOf(
                    ComandaItem(
                        productName = preparationAreaDisplayLabel(areaKey, _uiState.value.areas),
                        quantity = 1.0,
                        notes = "Prueba área",
                    ),
                ),
                textSize = settings.comandaTextSize,
            )
        } else {
            ComandaPrintInput(
                tableName = "Mesa 05",
                orderNumber = 42,
                waiterName = "Maria Lopez",
                items = listOf(
                    ComandaItem(
                        productName = "Pollo a la brasa",
                        quantity = 2.0,
                        modifierLines = listOf("+ Papas extra"),
                        notes = "Sin ají",
                    ),
                    ComandaItem(productName = "Chicha morada", quantity = 1.0),
                ),
                textSize = settings.comandaTextSize,
            )
        }

    private companion object {
        val PRECUENTA_SAMPLE = PrecuentaPrintInput(
            tableName = "Mesa 05",
            items = listOf(
                PrecuentaItem("Pollo a la brasa", 2.0, 38.0),
                PrecuentaItem("Chicha morada", 1.0, 8.0),
            ),
            total = 84.0,
        )

        fun documentSample() = DocumentPrintInput(
            docType = "NOTA DE VENTA",
            number = "NV001-00000001",
            issueDate = "2026-06-19",
            companyName = "Restaurante Demo",
            companyRuc = "20123456789",
            companyAddress = "Av. Principal 123",
            branchName = "Local principal",
            clientName = LabelKey.FINAL_CONSUMER.upper,
            clientDocNumber = "00000000",
            items = listOf(
                DocumentPrintLine("Pollo a la brasa", 2.0, 38.0, 76.0),
                DocumentPrintLine("Chicha morada", 1.0, 8.0, 8.0),
            ),
            subtotal = 71.19,
            taxAmount = 12.81,
            total = 84.0,
            currency = "PEN",
            payments = listOf(DocumentPrintPayment("Efectivo", 84.0)),
            legendText = null,
        )
    }
}
