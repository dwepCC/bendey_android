package com.bendey.restaurant.core.domain.locale

/**
 * Textos fijos escritos para Perú, adaptados al país del tenant. Gemelo de `localizeText` /
 * `hasReceiptDoc` de Tauri (`tenantLabels.ts`): mismas reglas.
 */
object CountryText {
    /** El país emite boleta además de factura (Perú). En Ecuador «Boleta» y «Factura» son lo mismo. */
    fun hasReceiptDoc(): Boolean =
        !LabelKey.DOC_RECEIPT.text.equals(LabelKey.DOC_INVOICE.text, ignoreCase = true)

    private val NOTE_ARTICLES = mapOf("una" to "un", "la" to "el", "de la" to "del", "a la" to "al", "esta" to "este", "esa" to "ese")

    /** «Nota de venta» → la etiqueta del país (Ecuador: «Comprobante interno»), con su plural y su artículo. */
    private fun localizeSalesNote(s: String): String {
        val label = LabelKey.DOC_SALES_NOTE.text
        if (label.equals("nota de venta", ignoreCase = true)) return s
        val plural = label.split(' ').joinToString(" ") { "${it}s" }
        fun like(sample: String, text: String) = when {
            sample == sample.uppercase() -> text.uppercase()
            sample.first().isUpperCase() -> text
            else -> text.lowercase()
        }
        return s
            .replace(Regex("""(?i)\b(de la|a la|una|la|esta|esa) (nota de venta)\b""")) { m ->
                val article = m.groupValues[1]
                val mapped = NOTE_ARTICLES.getValue(article.lowercase())
                (if (article.first().isUpperCase()) mapped.replaceFirstChar { it.uppercase() } else mapped) + " " + like(m.groupValues[2], label)
            }
            .replace(Regex("""(?i)\bnotas de venta\b""")) { like(it.value, plural) }
            .replace(Regex("""(?i)\bnota de venta\b""")) { like(it.value, label) }
    }

    /**
     * SUNAT → autoridad del país, IGV → su impuesto, «S/ 10» → «$10» y, si el país no tiene boleta,
     * «boletas y facturas» → «facturas». Regla «Perú idéntico»: en Perú devuelve el texto tal cual.
     */
    fun localize(s: String): String {
        if (s.isEmpty() || TenantLocaleHolder.current.isPeru) return s
        var out = s
        if (!hasReceiptDoc()) {
            out = out
                .replace(Regex("""(?i)(notas?) de venta, boletas y facturas""")) { "${it.groupValues[1]} de venta y facturas" }
                .replace(Regex("""(Notas?) de Venta, Boleta o Factura""")) { "${it.groupValues[1]} de Venta o Factura" }
                .replace(Regex("""\b([Bb])oletas, facturas""")) { if (it.groupValues[1] == "B") "Facturas" else "facturas" }
                .replace(Regex("""\b(boletas y facturas|facturas y boletas)\b"""), "facturas")
                .replace(Regex("""\b(Boletas y facturas|Facturas y boletas)\b"""), "Facturas")
                .replace(Regex("""\b(boleta o factura|factura o boleta)\b"""), "factura")
                .replace(Regex("""\b(Boleta o factura|Factura o boleta)\b"""), "Factura")
                .replace(Regex("""\b(boletas o facturas|facturas o boletas)\b"""), "facturas")
        }
        return localizeSalesNote(out)
            // Fuera de Perú la autoridad lleva artículo: «a SUNAT» → «al SRI».
            .replace(Regex("""\b([Aa]|[Dd]e|[Pp]or|[Ee]n) SUNAT\b""")) {
                val p = it.groupValues[1]
                p + (if (p.lowercase() in setOf("a", "de")) "l " else " el ") + LabelKey.TAX_AUTHORITY.text
            }
            .replace(Regex("""\bSUNAT\b"""), Regex.escapeReplacement(LabelKey.TAX_AUTHORITY.text))
            .replace(Regex("""\bIGV\b"""), Regex.escapeReplacement(LabelKey.TAX_NAME.text))
            .replace(Regex("""S/\s?(?=\d)"""), Regex.escapeReplacement(Money.prefix()))
    }
}
