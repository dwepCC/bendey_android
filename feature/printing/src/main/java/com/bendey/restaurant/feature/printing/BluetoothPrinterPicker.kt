package com.bendey.restaurant.feature.printing

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bendey.restaurant.core.data.printer.PrinterConnectionDraft
import com.bendey.restaurant.core.designsystem.theme.BendeySpacing
import com.bendey.restaurant.core.ui.components.BendeyPrimaryButton
import com.bendey.restaurant.core.ui.components.BendeySettingsDivider
import com.bendey.restaurant.core.ui.components.BendeySettingsOptionRow
import com.bendey.restaurant.core.ui.components.BendeySettingsRow
import com.bendey.restaurant.core.ui.components.BendeySettingsTone
import com.bendey.restaurant.platform.printing.transport.BluetoothDeviceInfo
import com.bendey.restaurant.platform.printing.transport.BluetoothState

/** Ya se pidió el permiso en este arranque: si lo negó, no se insiste en cada entrada. */
private var permissionAskedThisRun = false

private val CONNECT_PERMISSIONS: Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    } else {
        emptyArray()
    }

/** Hasta Android 11 el sistema exige la ubicación, pero solo para buscar impresoras nuevas. */
private val SEARCH_PERMISSIONS: Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) CONNECT_PERMISSIONS else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private fun Context.openAppSettings() {
    runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
}

/** Elegir la impresora Bluetooth, guiando por lo que falte: permiso, encenderlo o vincularla. */
@Composable
internal fun BluetoothPrinterPicker(draft: PrinterConnectionDraft, state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    when (state.bluetooth) {
        BluetoothState.UNSUPPORTED -> BendeySettingsRow(
            title = "Este equipo no tiene Bluetooth",
            subtitle = "Usa una impresora por Red o wifi.",
        )
        BluetoothState.NO_PERMISSION -> PermissionRow(viewModel)
        BluetoothState.OFF -> TurnOnRow(viewModel)
        BluetoothState.READY -> DeviceList(draft, state, viewModel)
    }
}

@Composable
private fun PermissionRow(viewModel: PrinterTestViewModel) {
    val context = LocalContext.current
    var tapped by rememberSaveable { mutableStateOf(false) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        // Tras varias negativas Android ya no pregunta: solo queda permitirlo desde los ajustes.
        if (tapped && result.values.any { !it }) {
            blocked = context.activity()?.shouldShowRequestPermissionRationale(CONNECT_PERMISSIONS.first()) == false
        }
        viewModel.refreshBluetooth()
    }
    LaunchedEffect(Unit) {
        if (!permissionAskedThisRun) {
            permissionAskedThisRun = true
            launcher.launch(CONNECT_PERMISSIONS)
        }
    }
    if (blocked) {
        BendeySettingsRow(
            title = "Abrir ajustes",
            subtitle = "Entra a Permisos y permite «Dispositivos cercanos».",
            icon = Icons.Default.Settings,
            onClick = { context.openAppSettings() },
        )
    } else {
        BendeySettingsRow(
            title = "Permitir Bluetooth",
            subtitle = "Hace falta para ver y usar tus impresoras.",
            icon = Icons.Default.Bluetooth,
            onClick = {
                tapped = true
                launcher.launch(CONNECT_PERMISSIONS)
            },
        )
    }
}

@Composable
private fun TurnOnRow(viewModel: PrinterTestViewModel) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { viewModel.refreshBluetooth() }
    BendeySettingsRow(
        title = "Encender Bluetooth",
        subtitle = "Está apagado. Enciéndelo para ver tus impresoras.",
        icon = Icons.Default.Bluetooth,
        onClick = { runCatching { launcher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } },
    )
}

@Composable
private fun DeviceList(draft: PrinterConnectionDraft, state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    val (printers, others) = state.pairedDevices.partition { it.maybePrinter }
    val selected = draft.bluetoothAddress

    @Composable
    fun deviceRow(device: BluetoothDeviceInfo) {
        BendeySettingsOptionRow(
            title = device.name,
            subtitle = if (state.lastPrint[device.address] == false) "No respondió la última vez · ${device.address}" else device.address,
            selected = selected == device.address,
            onSelect = { viewModel.editDraft { it.copy(bluetoothAddress = device.address) } },
        )
        BendeySettingsDivider()
    }

    if (selected.isNotBlank() && state.pairedDevices.none { it.address == selected }) {
        BendeySettingsRow(
            title = "Tu impresora ya no está vinculada",
            subtitle = "Vincúlala otra vez o elige otra de la lista.",
            tone = BendeySettingsTone.Problem,
        )
        BendeySettingsDivider()
    }
    printers.forEach { deviceRow(it) }
    if (others.isNotEmpty()) {
        var open by rememberSaveable { mutableStateOf(others.any { it.address == selected }) }
        BendeySettingsRow(
            title = if (open) "Ocultar otros dispositivos" else "Otros dispositivos (${others.size})",
            subtitle = "Audífonos, relojes y otros que no parecen impresoras.",
            onClick = { open = !open },
        )
        BendeySettingsDivider()
        if (open) others.forEach { deviceRow(it) }
    }
    PairSection(hasPrinters = printers.isNotEmpty(), state, viewModel)
}

@Composable
private fun PairSection(hasPrinters: Boolean, state: PrinterTestUiState, viewModel: PrinterTestViewModel) {
    val context = LocalContext.current
    var blocked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) {
            viewModel.searchPrinters()
        } else {
            blocked = context.activity()?.shouldShowRequestPermissionRationale(SEARCH_PERMISSIONS.first()) == false
        }
    }
    val search = {
        when {
            SEARCH_PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED } -> viewModel.searchPrinters()
            blocked -> context.openAppSettings()
            else -> launcher.launch(SEARCH_PERMISSIONS)
        }
    }

    state.foundPrinters.forEach { device ->
        val pairing = state.pairing == device.address
        BendeySettingsRow(
            title = device.name,
            subtitle = if (pairing) "Vinculando… Si pide un código, prueba 0000 o 1234." else "Cerca. Toca para vincularla.",
            icon = Icons.Default.Bluetooth,
            enabled = state.pairing == null,
            onClick = { viewModel.pairPrinter(device) },
        )
        BendeySettingsDivider()
    }
    when {
        state.searchingPrinters -> BendeySettingsRow(
            title = "Buscando impresoras cerca…",
            subtitle = "Deja la impresora encendida y junto a este equipo.",
            trailing = { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) },
        )
        hasPrinters || state.foundPrinters.isNotEmpty() || state.searchedPrinters -> BendeySettingsRow(
            title = when {
                state.searchedPrinters -> "Buscar otra vez"
                else -> "¿No está en la lista? Vincular otra"
            },
            subtitle = when {
                !state.searchedPrinters -> "Enciende la impresora y tócala cuando aparezca."
                state.foundPrinters.isEmpty() && Build.VERSION.SDK_INT < Build.VERSION_CODES.S ->
                    "No apareció ninguna. Revisa que esté encendida, cerca y con la ubicación de este equipo activada."
                state.foundPrinters.isEmpty() -> "No apareció ninguna. Revisa que esté encendida, cerca y sin usar por otro equipo."
                else -> "¿No aparece? Apágala y enciéndela."
            },
            icon = Icons.Default.BluetoothSearching,
            enabled = state.pairing == null,
            onClick = search,
        )
        else -> Column(Modifier.padding(BendeySpacing.s16)) {
            BendeyPrimaryButton(text = "Vincular impresora", icon = Icons.Default.BluetoothSearching, onClick = search)
        }
    }
    if (state.searchedPrinters && !state.searchingPrinters) {
        BendeySettingsDivider()
        BendeySettingsRow(
            title = "Abrir el Bluetooth del equipo",
            subtitle = "También puedes vincularla desde ahí.",
            icon = Icons.Default.Settings,
            onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } },
        )
    }
}
