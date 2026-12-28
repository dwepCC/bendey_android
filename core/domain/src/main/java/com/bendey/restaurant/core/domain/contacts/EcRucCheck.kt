package com.bendey.restaurant.core.domain.contacts

/**
 * Aviso para el RUC ecuatoriano de una persona natural (tercer dígito 0 a 5) cuya cédula no pasa el dígito
 * verificador. No es un error: hay RUC reales que no lo cumplen. La provincia y el tercer dígito imposibles los
 * rechaza el backend. Mismo criterio que el ERP y Resto Windows (`ecRuc.ts`).
 */
fun ecRucWarning(docType: ContactDocType, number: String): String? {
    val n = number.trim()
    if (docType != ContactDocType.EC_RUC || n.length != 13 || n.any { !it.isDigit() }) return null
    if (n[2].digitToInt() > 5 || cedulaDigitOk(n.take(10))) return null
    return "Este RUC no pasa el dígito verificador: revisa que esté bien escrito. Si es correcto, guarda otra vez."
}

internal fun cedulaDigitOk(cedula: String): Boolean {
    val sum = (0..8).sumOf { i ->
        val d = cedula[i].digitToInt() * if (i % 2 == 0) 2 else 1
        if (d > 9) d - 9 else d
    }
    return (10 - sum % 10) % 10 == cedula[9].digitToInt()
}

/** Avisa la primera vez que se guarda un RUC dudoso; si se guarda otra vez el mismo número, lo deja pasar. */
class EcRucConfirm {
    private var accepted = ""

    fun warningFor(form: ContactFormInput): String? {
        val warning = ecRucWarning(form.docType, form.docNumber) ?: return null
        if (accepted == form.docNumber.trim()) return null
        accepted = form.docNumber.trim()
        return warning
    }
}
