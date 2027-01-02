package com.bendey.restaurant.core.data.imports

import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipFile
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

/** Fila con datos: [number] es su número en Excel y [cells] el texto por columna (vacío si no hay celda). */
internal data class XlsxRow(val number: Int, val cells: List<String>)

/**
 * Lee la primera hoja de un .xlsx (un ZIP con XML) usando solo lo que trae Android. Las bibliotecas de Java
 * habituales (fastexcel-reader, POI) necesitan `javax.xml.stream`, que Android no tiene: cerraban la app.
 */
internal object XlsxSheetReader {

    /** @throws IllegalArgumentException si los bytes no son un .xlsx. */
    fun readFirstSheet(bytes: ByteArray): List<XlsxRow> {
        val parts = xmlParts(bytes)
        val sheet = firstSheetPath(parts)?.let(parts::get)
        requireNotNull(sheet) { "El archivo no es un Excel .xlsx válido" }
        val shared = parts["xl/sharedStrings.xml"]?.let { SharedStrings().also { h -> parse(it, h) }.values }.orEmpty()
        return SheetRows(shared).also { parse(sheet, it) }.rows
    }

    /** Con [ZipFile] (lee el índice) y no en flujo: hay programas que escriben ZIP64 y en flujo no se entienden. */
    private fun xmlParts(bytes: ByteArray): Map<String, ByteArray> {
        val file = File.createTempFile("importar", ".xlsx")
        try {
            file.writeBytes(bytes)
            return ZipFile(file).use { zip ->
                zip.entries().asSequence()
                    .filter { it.name.trimStart('/').startsWith("xl/") && (it.name.endsWith(".xml") || it.name.endsWith(".rels")) }
                    .associate { entry -> entry.name.trimStart('/') to zip.getInputStream(entry).use { it.readBytes() } }
            }
        } finally {
            file.delete()
        }
    }

    private fun firstSheetPath(parts: Map<String, ByteArray>): String? {
        var relationId: String? = null
        parse(parts["xl/workbook.xml"] ?: return null, onStart { name, attrs ->
            if (name == "sheet" && relationId == null) relationId = attrs.getValue("r:id")
        })
        var target: String? = null
        parts["xl/_rels/workbook.xml.rels"]?.let { rels ->
            parse(rels, onStart { name, attrs ->
                if (name == "Relationship" && attrs.getValue("Id") == relationId) target = attrs.getValue("Target")
            })
        }
        val path = target ?: return "xl/worksheets/sheet1.xml"
        return if (path.startsWith("/")) path.drop(1) else "xl/$path"
    }

    private fun parse(xml: ByteArray, handler: DefaultHandler) =
        SAXParserFactory.newInstance().newSAXParser().parse(ByteArrayInputStream(xml), handler)

    private fun onStart(block: (String, Attributes) -> Unit) = object : DefaultHandler() {
        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) =
            block(qName.substringAfter(':'), attributes)
    }

    /** Junta el texto de los elementos `<t>`, sin la guía fonética (`<rPh>`). */
    private class SharedStrings : DefaultHandler() {
        val values = mutableListOf<String>()
        private val text = StringBuilder()
        private var inText = false
        private var inPhonetic = false

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
            when (qName.substringAfter(':')) {
                "si" -> text.clear()
                "rPh" -> inPhonetic = true
                "t" -> inText = !inPhonetic
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (inText) text.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            when (qName.substringAfter(':')) {
                "t" -> inText = false
                "rPh" -> inPhonetic = false
                "si" -> values += text.toString()
            }
        }
    }

    private class SheetRows(private val shared: List<String>) : DefaultHandler() {
        val rows = mutableListOf<XlsxRow>()
        private var number = 0
        private val cells = mutableListOf<String>()
        private var column = 0
        private var type: String? = null
        private val text = StringBuilder()
        private var inValue = false

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
            when (qName.substringAfter(':')) {
                "row" -> {
                    number = attributes.getValue("r")?.toIntOrNull() ?: (number + 1)
                    cells.clear()
                }
                "c" -> {
                    // Excel omite las celdas vacías: la columna sale de la referencia («C5»).
                    column = attributes.getValue("r")?.let(::columnIndex) ?: cells.size
                    type = attributes.getValue("t")
                    text.clear()
                }
                "v", "t" -> inValue = true
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (inValue) text.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            when (qName.substringAfter(':')) {
                "v", "t" -> inValue = false
                "c" -> {
                    val raw = text.toString()
                    val value = if (type == "s") raw.trim().toIntOrNull()?.let(shared::getOrNull).orEmpty() else raw
                    while (cells.size <= column) cells += ""
                    cells[column] = value.trim()
                }
                "row" -> if (cells.any { it.isNotEmpty() }) rows += XlsxRow(number, cells.toList())
            }
        }

        private fun columnIndex(reference: String): Int =
            reference.takeWhile { it.isLetter() }.uppercase().fold(0) { acc, c -> acc * 26 + (c - 'A' + 1) } - 1
    }
}
