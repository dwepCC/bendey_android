package com.bendey.restaurant.core.domain.billing

private val CONNECTION_FAILURE = Regex("""https?://|dial tcp|connect(ion|ex)|timeout|EOF""", RegexOption.IGNORE_CASE)

/**
 * Motivo del último envío fallido, sin direcciones internas del servicio cuando fue un corte de conexión. Null si no
 * falló o si la autoridad tributaria ya respondió ([authorityMessage]).
 */
fun fiscalSendError(authorityMessage: String?, jobLastError: String?): String? {
    val raw = jobLastError?.trim().orEmpty()
    if (raw.isEmpty() || !authorityMessage.isNullOrBlank()) return null
    return if (CONNECTION_FAILURE.containsMatchIn(raw)) {
        "no hubo conexión con el servicio de facturación. Reintenta el envío en unos minutos."
    } else {
        raw
    }
}
