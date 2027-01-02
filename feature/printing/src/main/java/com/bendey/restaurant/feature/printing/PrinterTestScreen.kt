package com.bendey.restaurant.feature.printing

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bendey.restaurant.core.data.printer.PrinterConnectionDraft
import com.bendey.restaurant.core.data.printer.PrinterSlot
import com.bendey.restaurant.core.data.printer.printserver.PrintDeliveryMode
import com.bendey.restaurant.core.designsystem.theme.BendeyColors
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.domain.catalog.normalizedName
import com.bendey.restaurant.core.domain.catalog.preparationAreaDisplayLabel
import com.bendey.restaurant.core.domain.locale.CountryText
import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.ui.components.BendeyAlertDialog
import com.bendey.restaurant.core.ui.components.BendeyLoadingOverlay
import com.bendey.restaurant.core.ui.components.BendeyOutlinedButton
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeyScreenToolbar
import com.bendey.restaurant.core.ui.components.BendeySegmentedChoice
import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsGroup
import com.bendey.restaurant.core.ui.components.BendeySettingsOptionRow
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsSwitchRow
import com.bendey.restaurant.core.ui.components.BendeyTextButton
import com.bendey.restaurant.core.ui.components.BendeyTextField
import com.bendey.restaurant.core.ui.components.BendeyVerticalScrollColumn
import com.bendey.restaurant.core.ui.layout.BendeyContentWidth
import com.bendey.restaurant.core.ui.layout.bendeyCenteredMaxWidth
import com.bendey.restaurant.core.ui.layout.bendeySafeDrawingPadding
import com.bendey.restaurant.platform.printing.escpos.ComandaComboDisplay
import com.bendey.restaurant.platform.printing.escpos.ComandaTextSize
import com.bendey.restaurant.platform.printing.escpos.LogoSize
import com.bendey.restaurant.platform.printing.escpos.PaperWidthMm
import com.bendey.restaurant.platform.printing.transport.PrinterConnectionType

/** Mismas tres opciones, mismo orden y mismas etiquetas que Bendey Resto de Windows. */
private val COMBO_DISPLAY_OPTIONS = listOf(
    Triple(ComandaComboDisplay.DETAILED, "Detallada", "Cada combo con sus componentes, uno debajo del otro."),
    Triple(ComandaComboDisplay.GROUPED, "Agrupada", "Junta los combos iguales y suma lo que se repite. Ejemplo: 2 combos con papa, 2x Papa frita."),
    Triple(ComandaComboDisplay.PRODUCTS, "Solo productos", "Solo los platos a preparar, sin el nombre del combo. Los iguales van juntos."),
)

/** Ya se pidió el permiso de Bluetooth en este arranque: si lo negó, no se insiste en cada entrada. */
private var btPermissionAskedThisRun = false

/** Hasta Android 11 el sistema exige ubicación para ver las impresoras; desde el 12, los permisos propios. */
private val BT_PERMISSIONS: Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

/** Impresoras de este equipo: un inicio con el estado de cada ticket y una pantalla corta por tarea. */
@Composable
fun PrinterTestScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PrinterTestViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val goBack = { if (!viewModel.back()) onBack() }
    BackHandler(enabled = state.page != PrinterPage.Home) { goBack() }
    // Al volver de los ajustes del equipo puede haber una impresora recién emparejada.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPairedDevices() }

    Column(modifier = modifier.fillMaxSize().bendeySafeDrawingPadding()) {
        BendeyScreenToolbar(title = pageTitle(state), onBack = goBack)
        if (state.loaded) {
            // Cada pantalla empieza desde arriba.
            key(state.page) {
                BendeyVerticalScrollColumn(
                    modifier = Modifier.weight(1f).bendeyCenteredMaxWidth(BendeyContentWidth.Form),
                    contentPadding = PaddingValues(
                        start = BendeySpacing.s16,
                        end = BendeySpacing.s16,
                        top = BendeySpacing.s8,
                        bottom = BendeySpacing.s32,
                    ),
                    verticalArrangement = Arrangement.spacedBy(BendeySpacing.s24),
                ) {
                    when (val page = state.page) {
                        PrinterPage.Home -> HomePage(state, viewModel)
                        PrinterPage.Mode -> ModePage(state, viewModel)
                        PrinterPage.Comandas -> ComandasPage(state, viewModel)
                        PrinterPage.ComandaDesign -> ComandaDesignPage(state, viewModel)
                        PrinterPage.Comprobantes -> ComprobantesPage(state, viewModel)
                        is PrinterPage.Printer -> PrinterPageContent(page.slot, state, viewModel)
                        is PrinterPage.Area -> AreaPage(page.key, state, viewModel)
                    }
                }
            }
        }
    }

    if (state.confirmDiscard) {
        BendeyAlertDialog(
            onDismissRequest = viewModel::keepEditing,
            title = "¿Salir sin guardar?",
            message = "Cambiaste la impresora y todavía no lo guardaste.",
            confirmText = "Salir sin guardar",
            dismissText = "Seguir aquí",
            onConfirm = viewModel::discardAndBack,
        )
    }
    BendeyLoadingOverlay(visible = state.busy)
}

private fun pageTitle(state: PrinterTestUiState): String = when (val page = state.page) {
    PrinterPage.Home -> "Impresoras"
    PrinterPage.Mode -> "Cómo imprime este equipo"
    PrinterPage.Comandas -> "Comandas"
    PrinterPage.ComandaDesign -> "Diseño de la comanda"
    PrinterPage.Comprobantes -> "Comprobantes"
    is PrinterPage.Printer -> when (page.slot) {
        PrinterSlot.COMANDAS -> "Impresora principal"
        PrinterSlot.PRECUENTA -> "Precuenta"
        PrinterSlot.DOCUMENTOS -> "Impresora de comprobantes"
    }
    is PrinterPage.Area -> preparationAreaDisplayLabel(page.key, state.areas)
}

private val PrinterTestUiState.byComputer: Boolean get() = settings.deliveryMode == PrintDeliveryMode.SERVER

@Composable
private fun StatusRow(title: String, status: PrinterStatus, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    BendeySettingsRow(title = title, subtitle = status.text, tone = status.tone, icon = icon, onClick = onClick)
}

@Composable
private fun ColumnScope.HomePage(state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    Text(
        "Estos ajustes son solo de este equipo.",
        style = MaterialTheme.typography.bodyMedium,
        color = BendeyColors.OnSurfaceVariant,
    )
    BendeySettingsGroup(title = null) {
        StatusRow(
            title = "¿Cómo imprime este equipo?",
            status = modeStatus(state.settings),
            icon = if (state.byComputer) Icons.Default.Computer else Icons.Default.Print,
        ) { viewModel.open(PrinterPage.Mode) }
    }
    BendeySettingsGroup(title = "Qué quieres configurar") {
        StatusRow("Comandas", comandasHomeStatus(state.settings, state::deviceName), Icons.Default.Restaurant) {
            viewModel.open(PrinterPage.Comandas)
        }
        BendeySettingsDivider()
        StatusRow("Precuenta", slotStatus(state.settings, PrinterSlot.PRECUENTA, state::deviceName), Icons.Default.ReceiptLong) {
            viewModel.open(PrinterPage.Printer(PrinterSlot.PRECUENTA))
        }
        BendeySettingsDivider()
        StatusRow("Comprobantes", comprobantesHomeStatus(state.settings, state::deviceName), Icons.Default.Description) {
            viewModel.open(PrinterPage.Comprobantes)
        }
    }
}

@Composable
private fun ColumnScope.ModePage(state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    BendeySettingsGroup(title = null) {
        BendeySettingsOptionRow(
            title = "Directo a la impresora",
            subtitle = "Este equipo se conecta a la impresora por Bluetooth o por la red.",
            selected = !state.byComputer,
            onSelect = { viewModel.setDeliveryMode(PrintDeliveryMode.LOCAL) },
        )
        BendeySettingsDivider()
        BendeySettingsOptionRow(
            title = "Por la computadora",
            subtitle = "Envía todo a una computadora con Bendey Resto, y ella imprime.",
            selected = state.byComputer,
            onSelect = { viewModel.setDeliveryMode(PrintDeliveryMode.SERVER) },
        )
    }
    if (!state.byComputer) return

    val nearbyWifiLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.scanPrintServers()
    }
    val selected = state.settings.printServer?.takeIf { it.isReady() }
    BendeySettingsGroup(title = "Computadora que imprime") {
        BendeySettingsRow(
            title = selected?.displayName?.ifBlank { null } ?: if (selected != null) "Computadora" else "Todavía no has elegido una",
            subtitle = selected?.let { server ->
                listOf(server.branchName, server.resolvedHost()).filter { it.isNotBlank() }.joinToString(" · ")
            },
            icon = Icons.Default.Computer,
        )
    }
    BendeySettingsGroup(
        title = "Buscar en la red",
        note = "La computadora debe estar encendida, con Bendey Resto abierto y en la misma red wifi. Puede tardar unos 15 segundos.",
    ) {
        state.discoveredServers.forEach { server ->
            BendeySettingsOptionRow(
                title = server.displayName,
                subtitle = listOf(server.branchName, server.host).filter { it.isNotBlank() }.joinToString(" · "),
                selected = selected?.serverId == server.serverId,
                onSelect = { viewModel.selectPrintServer(server) },
            )
            BendeySettingsDivider()
        }
        BendeyTextButton(
            text = if (state.scanning) "Buscando…" else "Buscar computadoras",
            enabled = !state.scanning,
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    nearbyWifiLauncher.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
                } else {
                    viewModel.scanPrintServers()
                }
            },
            modifier = Modifier.padding(horizontal = BendeySpacing.s8, vertical = BendeySpacing.s4),
        )
    }
    BendeySettingsGroup(title = "¿No aparece? Escribe su IP", note = "Es la misma IP que abre Bendey Resto de esa computadora.") {
        BendeyTextField(
            value = state.serverHost,
            onValueChange = viewModel::setServerHost,
            label = "IP de la computadora",
            placeholder = "192.168.1.20",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.padding(BendeySpacing.s16),
        )
    }
    Actions(state) {
        BendeyPrimaryButton(text = "Guardar y probar", onClick = viewModel::saveAndTestServer, enabled = !state.busy)
    }
}

@Composable
private fun ColumnScope.ComandasPage(state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    val settings = state.settings
    BendeySettingsGroup(title = null) {
        BendeySettingsSwitchRow(
            title = "Imprimir al enviar a cocina",
            subtitle = if (settings.autoPrintComandas) "La comanda sale sola." else "No sale sola. Puedes imprimirla a mano.",
            checked = settings.autoPrintComandas,
            onCheckedChange = viewModel::setAutoPrintComandas,
        )
    }

    if (state.byComputer) {
        ComputerDecidesNote("qué áreas imprimen, en qué impresora, el diseño de la comanda y si se imprime lo anulado")
        Actions(state) {
            BendeyOutlinedButton(text = "Imprimir prueba", onClick = viewModel::printSample, enabled = !state.busy, fillWidth = true)
        }
        return
    }

    BendeySettingsGroup(title = "Impresora principal", note = "Aquí salen las comandas de las áreas que no tienen su propia impresora.") {
        StatusRow(
            title = "Impresora",
            status = slotStatus(settings, PrinterSlot.COMANDAS, state::deviceName),
            icon = Icons.Default.Print,
        ) { viewModel.open(PrinterPage.Printer(PrinterSlot.COMANDAS)) }
    }

    BendeySettingsGroup(
        title = "Áreas",
        note = when {
            state.areas.isEmpty() -> null
            !settings.autoPrintComandas -> "Para elegir qué áreas imprimen, prende «Imprimir al enviar a cocina»."
            else -> "Apaga las áreas que trabajan con pantalla: el pedido les llega igual y puedes reimprimir a mano."
        },
    ) {
        when {
            state.areas.isNotEmpty() -> state.areas.forEachIndexed { index, area ->
                val areaKey = area.normalizedName()
                val status = areaStatus(settings, areaKey, state::deviceName)
                if (index > 0) BendeySettingsDivider()
                BendeySettingsSwitchRow(
                    title = area.name,
                    subtitle = status.text,
                    tone = status.tone,
                    checked = settings.isComandaAreaAutoPrintEnabled(areaKey),
                    onCheckedChange = { viewModel.setComandaAreaAutoPrint(areaKey, it) },
                    enabled = settings.autoPrintComandas,
                    onClick = { viewModel.open(PrinterPage.Area(areaKey)) },
                )
            }
            state.areasLoading -> BendeySettingsRow(title = "Cargando áreas…")
            state.areasFailed -> BendeySettingsRow(
                title = "No se pudieron cargar las áreas",
                subtitle = "Toca para intentarlo otra vez.",
                onClick = viewModel::loadAreas,
            )
            else -> BendeySettingsRow(
                title = "Todavía no tienes áreas",
                subtitle = "Todo sale en la impresora principal. Puedes crearlas en Áreas de preparación.",
            )
        }
    }

    BendeySettingsGroup(title = "Más opciones") {
        BendeySettingsRow(
            title = "Diseño de la comanda",
            subtitle = listOf(
                if (settings.comandaTextSize == ComandaTextSize.MEDIANO) "Letra mediana" else "Letra grande",
                "combos: " + COMBO_DISPLAY_OPTIONS.first { it.first == settings.comandaComboDisplay }.second.lowercase(),
            ).joinToString(" · "),
            onClick = { viewModel.open(PrinterPage.ComandaDesign) },
        )
        BendeySettingsDivider()
        BendeySettingsSwitchRow(
            title = "Imprimir cuando se anula",
            subtitle = "Si anulas un plato ya impreso, avisa en su área con el motivo y quién anuló.",
            checked = settings.printVoidComandas,
            onCheckedChange = viewModel::setPrintVoidComandas,
        )
    }

    Actions(state) {
        BendeyOutlinedButton(text = "Imprimir prueba", onClick = viewModel::printSample, enabled = !state.busy, fillWidth = true)
    }
}

@Composable
private fun ColumnScope.ComandaDesignPage(state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    BendeySettingsGroup(title = "Tamaño de la letra") {
        BendeySegmentedChoice(
            options = listOf(ComandaTextSize.DEFAULT to "Grande", ComandaTextSize.MEDIANO to "Mediana"),
            selected = state.settings.comandaTextSize,
            onSelect = viewModel::setComandaTextSize,
        )
    }
    BendeySettingsGroup(title = "Combos", note = "Solo cambia el papel. La pantalla de cocina sigue igual.") {
        COMBO_DISPLAY_OPTIONS.forEachIndexed { index, (value, label, hint) ->
            if (index > 0) BendeySettingsDivider()
            BendeySettingsOptionRow(
                title = label,
                subtitle = hint,
                selected = state.settings.comandaComboDisplay == value,
                onSelect = { viewModel.setComandaComboDisplay(value) },
            )
        }
    }
    Actions(state) {
        BendeyOutlinedButton(text = "Imprimir prueba", onClick = viewModel::printSample, enabled = !state.busy, fillWidth = true)
    }
}

@Composable
private fun ColumnScope.ComprobantesPage(state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    val settings = state.settings
    BendeySettingsGroup(title = null) {
        BendeySettingsSwitchRow(
            title = "Imprimir al cobrar",
            subtitle = if (settings.autoPrintDocuments) "El comprobante sale solo." else "No sale solo. Puedes imprimirlo a mano.",
            checked = settings.autoPrintDocuments,
            onCheckedChange = viewModel::setAutoPrintDocuments,
        )
        if (!state.byComputer) {
            BendeySettingsDivider()
            BendeySettingsSwitchRow(
                title = "Abrir el cajón de dinero",
                subtitle = "Al imprimir el comprobante. El cajón debe estar conectado a la impresora.",
                checked = settings.openCashDrawerOnDocument,
                onCheckedChange = viewModel::setOpenCashDrawerOnDocument,
            )
        }
    }
    if (state.byComputer) {
        ComputerDecidesNote("la impresora de los comprobantes y si se abre el cajón de dinero")
    } else {
        BendeySettingsGroup(
            title = "Impresora",
            note = "Para ${LabelKey.DOC_RECEIPT.text.lowercase()}s, ${LabelKey.DOC_INVOICE.text.lowercase()}s y ${CountryText.localize("notas de venta")}.",
        ) {
            StatusRow("Impresora", slotStatus(settings, PrinterSlot.DOCUMENTOS, state::deviceName), Icons.Default.Print) {
                viewModel.open(PrinterPage.Printer(PrinterSlot.DOCUMENTOS))
            }
        }
    }
    BendeySettingsGroup(title = "Tamaño del logo") {
        BendeySegmentedChoice(
            options = listOf(LogoSize.SMALL to "Pequeño", LogoSize.MEDIUM to "Mediano", LogoSize.LARGE to "Grande"),
            selected = settings.documentLogoSize,
            onSelect = viewModel::setDocumentLogoSize,
        )
    }
    Actions(state) {
        BendeyOutlinedButton(text = "Imprimir prueba", onClick = viewModel::printSample, enabled = !state.busy, fillWidth = true)
    }
}

@Composable
private fun ColumnScope.PrinterPageContent(slot: PrinterSlot, state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    if (state.byComputer) {
        ComputerDecidesNote("en qué impresora sale")
        Actions(state) {
            BendeyOutlinedButton(text = "Imprimir prueba", onClick = viewModel::printSample, enabled = !state.busy, fillWidth = true)
        }
        return
    }
    ConnectionForm(allowMain = slot != PrinterSlot.COMANDAS, state = state, viewModel = viewModel)
}

@Composable
private fun ColumnScope.AreaPage(areaKey: String, state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    val settings = state.settings
    val auto = settings.isComandaAreaAutoPrintEnabled(areaKey)
    BendeySettingsGroup(
        title = null,
        note = if (settings.autoPrintComandas) null else "Está apagado «Imprimir al enviar a cocina», así que ninguna área imprime sola.",
    ) {
        BendeySettingsSwitchRow(
            title = "Imprimir sus comandas",
            subtitle = if (auto) "Salen solas al enviar a cocina." else "No salen solas. El pedido llega igual a la pantalla.",
            checked = auto,
            onCheckedChange = { viewModel.setComandaAreaAutoPrint(areaKey, it) },
            enabled = settings.autoPrintComandas,
        )
    }
    ConnectionForm(allowMain = true, state = state, viewModel = viewModel)
}

/** Dónde imprime, cómo se conecta y qué papel usa. Se guarda con el botón. */
@Composable
private fun ColumnScope.ConnectionForm(allowMain: Boolean, state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    val draft = state.draft ?: return
    if (allowMain) {
        BendeySettingsGroup(title = "¿Dónde imprime?") {
            BendeySettingsOptionRow(
                title = "En la impresora principal",
                subtitle = if (state.settings.comandas.isConfigured) {
                    printerDescription(state.settings.comandas, state::deviceName)
                } else {
                    "Todavía no está elegida. Hazlo en Comandas."
                },
                selected = draft.useMain,
                onSelect = { viewModel.editDraft { it.copy(useMain = true) } },
            )
            BendeySettingsDivider()
            BendeySettingsOptionRow(
                title = "En su propia impresora",
                selected = !draft.useMain,
                onSelect = { viewModel.editDraft { it.copy(useMain = false) } },
            )
        }
    }
    if (!draft.useMain) {
        BendeySettingsGroup(title = "Conexión") {
            BendeySegmentedChoice(
                options = listOf(PrinterConnectionType.BLUETOOTH to "Bluetooth", PrinterConnectionType.TCP to "Red o wifi"),
                selected = draft.connectionType,
                onSelect = { type -> viewModel.editDraft { it.copy(connectionType = type) } },
            )
            BendeySettingsDivider()
            when (draft.connectionType) {
                PrinterConnectionType.BLUETOOTH -> BluetoothList(draft, state, viewModel)
                PrinterConnectionType.TCP -> NetworkFields(draft, viewModel)
            }
        }
        if (draft.connectionType == PrinterConnectionType.BLUETOOTH) {
            Text(
                "Si cierras la aplicación o apagas la impresora, vuelve aquí y toca «Guardar y probar» para conectarla otra vez.",
                style = MaterialTheme.typography.bodySmall,
                color = BendeyColors.OnSurfaceVariant,
                modifier = Modifier.padding(horizontal = BendeySpacing.s4),
            )
        }
        BendeySettingsGroup(title = "Ancho del papel") {
            BendeySegmentedChoice(
                options = listOf(PaperWidthMm.W80 to "80 mm", PaperWidthMm.W58 to "58 mm"),
                selected = draft.paperWidth,
                onSelect = { width -> viewModel.editDraft { it.copy(paperWidth = width) } },
            )
        }
    }
    Actions(state) {
        BendeyPrimaryButton(text = "Guardar y probar", onClick = { viewModel.savePrinter(andTest = true) }, enabled = !state.busy)
        if (state.hasUnsavedPrinter) {
            BendeyOutlinedButton(
                text = "Guardar sin probar",
                onClick = { viewModel.savePrinter(andTest = false) },
                enabled = !state.busy,
                fillWidth = true,
            )
        }
    }
}

@Composable
private fun BluetoothList(draft: PrinterConnectionDraft, state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    val context = LocalContext.current
    val granted = { BT_PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED } }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshPairedDevices()
    }
    LaunchedEffect(Unit) {
        if (!granted() && !btPermissionAskedThisRun) {
            btPermissionAskedThisRun = true
            permissionLauncher.launch(BT_PERMISSIONS)
        }
    }
    if (!granted()) {
        BendeySettingsRow(
            title = "Permitir Bluetooth",
            subtitle = "Hace falta para ver y usar tus impresoras.",
            onClick = { permissionLauncher.launch(BT_PERMISSIONS) },
        )
        return
    }
    state.pairedDevices.forEach { device ->
        BendeySettingsOptionRow(
            title = device.name,
            subtitle = device.address,
            selected = draft.bluetoothAddress == device.address,
            onSelect = { viewModel.editDraft { it.copy(bluetoothAddress = device.address) } },
        )
        BendeySettingsDivider()
    }
    BendeySettingsRow(
        title = if (state.pairedDevices.isEmpty()) "No hay impresoras emparejadas" else "¿No está en la lista?",
        subtitle = "Enciende la impresora y emparéjala en el Bluetooth del equipo. Toca para abrirlo.",
        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } },
    )
}

@Composable
private fun NetworkFields(draft: PrinterConnectionDraft, viewModel: PrinterTestViewModel) {
    Column(Modifier.padding(BendeySpacing.s16), verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
        BendeyTextField(
            value = draft.tcpHost,
            onValueChange = { host -> viewModel.editDraft { it.copy(tcpHost = host) } },
            label = "IP de la impresora",
            placeholder = "192.168.1.50",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        BendeyTextField(
            value = draft.tcpPort,
            onValueChange = { port -> viewModel.editDraft { it.copy(tcpPort = port.filter(Char::isDigit).take(5)) } },
            label = "Puerto",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Text(
            "La IP sale en la hoja de prueba de la impresora. El puerto casi siempre es 9100.",
            style = MaterialTheme.typography.bodySmall,
            color = BendeyColors.OnSurfaceVariant,
        )
    }
}

@Composable
private fun ComputerDecidesNote(what: String) {
    BendeySettingsGroup(title = null) {
        BendeySettingsRow(
            title = "Lo decide la computadora",
            subtitle = "Este equipo imprime por la computadora. En ella se elige $what.",
            icon = Icons.Default.Computer,
        )
    }
}

/** Botones de la pantalla con el resultado pegado a ellos, para que se vea sin buscarlo. */
@Composable
private fun Actions(state: PrinterTestUiState, buttons: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(BendeySpacing.s12)) {
        state.message?.let {
            Text(
                it.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (it.isError) BendeyColors.ErrorText else BendeyColors.SuccessText,
            )
        }
        buttons()
    }
}
