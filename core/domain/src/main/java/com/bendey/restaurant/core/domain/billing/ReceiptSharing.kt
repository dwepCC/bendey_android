package com.bendey.restaurant.core.domain.billing

import com.bendey.restaurant.core.domain.locale.LabelKey
import com.bendey.restaurant.core.domain.locale.Money
import com.bendey.restaurant.core.domain.locale.TenantLocale
import com.bendey.restaurant.core.domain.locale.TenantLocaleHolder
import java.io.File
import java.net.URLEncoder
import kotlinx.coroutines.flow.StateFlow

enum class ReceiptPdfFormat(val label: String, val code: String) {
    TICKET("Ticket", "ticket"),
    A4("A4", "a4"),
}

/** Las dos aplicaciones de WhatsApp que puede tener el equipo. */
enum class WhatsAppApp(val label: String, val packageName: String) {
    PERSONAL("WhatsApp", "com.whatsapp"),
    BUSINESS("WhatsApp Business", "com.whatsapp.w4b"),
}

enum class ReceiptTask { LINK, PDF }

data class ReceiptNotice(val text: String, val isError: Boolean)

data class ReceiptActionsState(
    val saleId: Int = 0,
    val printData: SalePrintData? = null,
    val hasPrinter: Boolean = false,
    /** Ya salió en papel al menos una vez: el botón dice «Reimprimir». */
    val printed: Boolean = false,
    /** El ticket está saliendo; mientras tanto se puede ver, enviar o cerrar. */
    val printing: Boolean = false,
    val whatsApps: List<WhatsAppApp> = emptyList(),
    val running: ReceiptTask? = null,
    val notice: ReceiptNotice? = null,
)

/** Lo que se puede hacer con el comprobante de una venta. Lo comparten Vender, Mesas y Ventas. */
interface ReceiptActions {
    val state: StateFlow<ReceiptActionsState>

    /** Prepara la ventana para una venta. Si su impresión automática ya empezó, conserva cómo va. */
    fun open(saleId: Int, printData: SalePrintData?, printed: Boolean = false)

    /**
     * Impresión automática de una venta recién cobrada, si está activada. Corre por detrás: el cobro no
     * espera a la impresora. Si falla, lo dice la ventana o, si ya se cerró, un aviso breve.
     */
    fun autoPrint(saleId: Int, printData: SalePrintData?)
    fun print()

    /** El PDF para verlo en pantalla, o null si no se pudo crear. */
    suspend fun pdf(format: ReceiptPdfFormat): File?

    /** Sube el PDF y abre el chat con el enlace. [phone] ya normalizado; null = se elige el contacto en WhatsApp. */
    fun sendLink(phone: String?, format: ReceiptPdfFormat, app: WhatsAppApp?)

    /** Abre WhatsApp con el PDF adjunto; el contacto se elige ahí. */
    fun sendPdf(format: ReceiptPdfFormat, app: WhatsAppApp?)
    fun clearNotice()

    /** La ventana se cerró: cancela el envío en curso (la impresión sigue). */
    fun close()
}

/**
 * Número listo para `wa.me`: con código de país y solo dígitos. Null si no es un celular válido.
 * Un número de otro país se acepta si se escribe con «+».
 */
fun whatsAppNumber(raw: String?, locale: TenantLocale = TenantLocaleHolder.current): String? {
    val text = raw.orEmpty().trim()
    val digits = text.filter(Char::isDigit).let { if (it.startsWith("00")) it.drop(2) else it }
    val prefix = locale.phonePrefix.filter(Char::isDigit)
    val national = when {
        digits.startsWith(prefix) && digits.length == prefix.length + 9 -> digits.drop(prefix.length)
        !locale.isPeru && digits.length == 10 && digits.startsWith("0") -> digits.drop(1)
        else -> digits
    }
    // Perú y Ecuador: el celular son 9 dígitos que empiezan en 9.
    if (national.length == 9 && national.startsWith("9")) return prefix + national
    val international = text.startsWith("+") || text.startsWith("00")
    return digits.takeIf { international && !it.startsWith(prefix) && it.length in 8..15 }
}

fun whatsAppUrl(phone: String?, message: String): String =
    "https://wa.me/${phone.orEmpty()}?text=" + URLEncoder.encode(message, "UTF-8").replace("+", "%20")

private val GENERIC_CLIENT = Regex("""varios|gen[eé]ric|consumidor final""", RegexOption.IGNORE_CASE)

private fun SalePrintData.hasGenericClient(): Boolean =
    clientName.isNullOrBlank() || GENERIC_CLIENT.containsMatchIn(clientName) ||
        clientDocNumber.orEmpty().let { it.length >= 8 && (it.all { c -> c == '9' } || it.all { c -> c == '0' }) }

/** El celular del cliente de la venta. «Clientes Varios» puede tener uno guardado, pero no es de quien compró. */
fun SalePrintData.receiptClientPhone(): String =
    clientPhone?.trim()?.takeIf { !hasGenericClient() && whatsAppNumber(it) != null }.orEmpty()

/** «Hola Juan, le enviamos su boleta B001-25 de La Parrilla por S/ 45.00…», con el enlace si lo hay. */
fun receiptWhatsAppMessage(data: SalePrintData, url: String? = null): String {
    val name = data.clientName?.trim()?.takeUnless { data.hasGenericClient() }
    val doc = when (data.sunatCode) {
        "01" -> LabelKey.DOC_INVOICE
        "03" -> LabelKey.DOC_RECEIPT
        "04", "07" -> LabelKey.DOC_CREDIT_NOTE
        "05", "08" -> LabelKey.DOC_DEBIT_NOTE
        else -> LabelKey.DOC_SALES_NOTE
    }.text.lowercase()
    val symbol = Money.documentSymbol(data.currency)
    val amount = symbol + (if (symbol == "$") "" else " ") + Money.amount(data.total)
    val greeting = if (name == null) "Hola, " else "Hola $name, "
    val body = "${greeting}le enviamos su $doc ${data.number} de ${data.companyName.trim()} por $amount. Gracias por su preferencia."
    return if (url.isNullOrBlank()) body else "$body\n\nVer comprobante: $url"
}
