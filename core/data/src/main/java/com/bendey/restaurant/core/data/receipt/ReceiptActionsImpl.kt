package com.bendey.restaurant.core.data.receipt

import dagger.hilt.android.qualifiers.ApplicationContext
import com.bendey.restaurant.core.domain.print.PrintOutcome
import android.widget.Toast
import android.content.Context
import com.bendey.restaurant.core.data.export.BendeyFileShareService
import com.bendey.restaurant.core.data.export.ExportShareResult
import com.bendey.restaurant.core.data.printer.DocumentPrintService
import com.bendey.restaurant.core.domain.billing.ReceiptActions
import com.bendey.restaurant.core.domain.billing.ReceiptActionsState
import com.bendey.restaurant.core.domain.billing.ReceiptNotice
import com.bendey.restaurant.core.domain.billing.ReceiptPdfFormat
import com.bendey.restaurant.core.domain.billing.ReceiptTask
import com.bendey.restaurant.core.domain.billing.SalePrintData
import com.bendey.restaurant.core.domain.billing.WhatsAppApp
import com.bendey.restaurant.core.domain.billing.receiptWhatsAppMessage
import com.bendey.restaurant.core.domain.model.AppResult
import com.bendey.restaurant.core.network.api.ReceiptLinkApi
import com.bendey.restaurant.core.network.client.TenantRetrofitProvider
import com.bendey.restaurant.core.network.error.apiCall
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

/** La impresión vive fuera de la pantalla: cerrar la ventana no corta un ticket a la mitad. */
@Singleton
class ReceiptActionsImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pdfService: ReceiptPdfService,
    private val printService: DocumentPrintService,
    private val shareService: BendeyFileShareService,
    private val retrofit: TenantRetrofitProvider,
) : ReceiptActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(ReceiptActionsState())
    override val state: StateFlow<ReceiptActionsState> = _state.asStateFlow()
    private var sendJob: Job? = null

    /** Venta cuya ventana ya se cerró: su falla de impresión ya no se ve ahí. */
    private var closedSaleId: Int? = null

    override fun open(saleId: Int, printData: SalePrintData?, printed: Boolean) {
        sendJob?.cancel()
        closedSaleId = null
        val same = _state.value.takeIf { it.saleId == saleId }
        _state.value = ReceiptActionsState(
            saleId = saleId,
            printData = printData,
            printed = printed || same?.printed == true,
            printing = same?.printing == true,
            hasPrinter = true, // hasta saberlo, para no pedir configurar una que ya existe
            whatsApps = shareService.installedWhatsApps(),
            notice = same?.notice,
        )
        scope.launch {
            val ready = printService.hasConfiguredPrinter()
            update(saleId) { it.copy(hasPrinter = ready) }
        }
    }

    override fun autoPrint(saleId: Int, printData: SalePrintData?) {
        val data = printData ?: return
        closedSaleId = null
        _state.value = ReceiptActionsState(saleId = saleId, printData = data, hasPrinter = true, printing = true)
        scope.launch {
            val outcome = runPrint(data, force = false)
            val ok = outcome?.isPrinted == true
            val error = outcome?.takeUnless { it.isPrinted }?.message
            update(saleId) {
                it.copy(
                    printing = false,
                    printed = it.printed || ok,
                    notice = if (error != null) ReceiptNotice(error, isError = true) else it.notice,
                )
            }
            if (error != null && closedSaleId == saleId) {
                Toast.makeText(context, "${data.number} no se imprimió. Puedes reimprimirlo desde Ventas.", Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Null si no correspondía imprimir (automática apagada o sin impresora elegida). */
    private suspend fun runPrint(data: SalePrintData, force: Boolean): PrintOutcome? = try {
        printService.printSaleDocument(data, force)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        PrintOutcome.failed(null)
    }

    /** Solo si la ventana sigue en la misma venta. */
    private fun update(saleId: Int, change: (ReceiptActionsState) -> ReceiptActionsState) =
        _state.update { if (it.saleId == saleId) change(it) else it }

    override fun print() {
        val current = _state.value
        val data = current.printData ?: return
        if (current.printing) return
        _state.value = current.copy(printing = true, notice = null)
        scope.launch {
            val outcome = runPrint(data, force = true)
            val ok = outcome?.isPrinted == true
            update(current.saleId) {
                it.copy(
                    printing = false,
                    printed = it.printed || ok,
                    notice = if (ok) ReceiptNotice("Comprobante impreso", isError = false)
                    else ReceiptNotice(outcome?.message ?: "No se pudo imprimir el comprobante", isError = true),
                )
            }
        }
    }

    private fun begin(task: ReceiptTask): Pair<Int, SalePrintData>? {
        val current = _state.value
        val data = current.printData ?: return null
        if (current.running != null) return null
        _state.value = current.copy(running = task, notice = null)
        return current.saleId to data
    }

    override suspend fun pdf(format: ReceiptPdfFormat): File? {
        val data = _state.value.printData ?: return null
        return try {
            withContext(Dispatchers.IO) { pdfService.generate(data, format) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override fun sendLink(phone: String?, format: ReceiptPdfFormat, app: WhatsAppApp?) =
        send(ReceiptTask.LINK) { saleId, data ->
            when (val link = upload(saleId, pdfService.generate(data, format), format)) {
                is AppResult.Success -> withContext(Dispatchers.Main) {
                    shareService.openWhatsAppChat(phone, receiptWhatsAppMessage(data, link.data), app)
                }.errorText()
                is AppResult.Error -> "No se pudo crear el enlace: ${link.message} También puedes adjuntar el PDF."
                AppResult.Loading -> null
            }
        }

    override fun sendPdf(format: ReceiptPdfFormat, app: WhatsAppApp?) =
        send(ReceiptTask.PDF) { _, data ->
            val file = pdfService.generate(data, format)
            withContext(Dispatchers.Main) {
                shareService.sharePdfWhatsApp(file, receiptWhatsAppMessage(data), app)
            }.errorText()
        }

    private fun ExportShareResult.errorText() = (this as? ExportShareResult.Failure)?.userMessage

    /** [block] corre en segundo plano y devuelve el error a mostrar, o null si salió bien. */
    private fun send(task: ReceiptTask, block: suspend (Int, SalePrintData) -> String?) {
        val (saleId, data) = begin(task) ?: return
        sendJob = scope.launch {
            val error = try {
                withContext(Dispatchers.IO) { block(saleId, data) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                shareService.failureFrom(e).userMessage
            }
            update(saleId) { it.copy(running = null, notice = error?.let { text -> ReceiptNotice(text, isError = true) }) }
        }
    }

    private suspend fun upload(saleId: Int, file: File, format: ReceiptPdfFormat): AppResult<String> = apiCall {
        val part = MultipartBody.Part.createFormData("file", file.name, file.asRequestBody("application/pdf".toMediaType()))
        retrofit.create<ReceiptLinkApi>().create(saleId, part, format.code.toRequestBody("text/plain".toMediaType())).url
    }

    override fun close() {
        sendJob?.cancel()
        closedSaleId = _state.value.saleId
        _state.update { it.copy(running = null, notice = null) }
    }

    override fun clearNotice() = _state.update { it.copy(notice = null) }
}
