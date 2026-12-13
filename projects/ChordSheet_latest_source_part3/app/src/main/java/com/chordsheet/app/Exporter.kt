package com.chordsheet.app

import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object Exporter {
    fun pdf(lines: List<SheetLine>, out: OutputStream) {
        val wp = wordPaint(14f)
        val cp = chordPaint(12f)
        val pad = 36f
        val doc = PdfDocument()
        var n = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, n).create())
        var offset = 0f
        for (c in layoutSheet(lines, 595f, pad, wp, cp)) {
            if (c.y - offset + rowHeight(wp, cp) > 842 - pad) {
                doc.finishPage(page)
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++n).create())
                offset = c.y - pad
            }
            drawCell(page.canvas, c, c.y - offset, wp, cp)
        }
        doc.finishPage(page)
        try { doc.writeTo(out) } finally { doc.close() }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun cell(text: String, chord: Boolean): String {
        val pPr = if (chord) "<w:jc w:val=\"right\"/>" else "<w:bidi/>"
        val rPr = if (chord) "<w:b/><w:color w:val=\"5B4BE1\"/><w:sz w:val=\"24\"/>"
        else "<w:sz w:val=\"28\"/><w:szCs w:val=\"28\"/><w:rtl/>"
        return "<w:tc><w:tcPr><w:tcW w:w=\"0\" w:type=\"auto\"/></w:tcPr><w:p><w:pPr>$pPr</w:pPr>" +
            "<w:r><w:rPr>$rPr</w:rPr><w:t xml:space=\"preserve\">${esc(text)}</w:t></w:r></w:p></w:tc>"
    }

    /** Minimal .docx: one RTL table per line (chords row above words row). */
    fun docx(lines: List<SheetLine>, out: OutputStream) {
        val body = StringBuilder()
        for (line in lines) for (row in line.words.chunked(8)) {
            body.append("<w:tbl><w:tblPr><w:bidiVisual/><w:tblW w:w=\"0\" w:type=\"auto\"/></w:tblPr><w:tblGrid>")
            repeat(row.size) { body.append("<w:gridCol/>") }
            body.append("</w:tblGrid><w:tr>")
            row.forEach { body.append(cell(it.chords.joinToString("  "), true)) }
            body.append("</w:tr><w:tr>")
            row.forEach { body.append(cell(it.text, false)) }
            body.append("</w:tr></w:tbl><w:p/>")
        }
        val head = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        val files = listOf(
            "[Content_Types].xml" to "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/word/document.xml\" " +
                "ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>",
            "_rels/.rels" to "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" " +
                "Target=\"word/document.xml\"/></Relationships>",
            "word/document.xml" to "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
                "<w:body>$body</w:body></w:document>",
        )
        ZipOutputStream(out).use { z ->
            for ((name, xml) in files) {
                z.putNextEntry(ZipEntry(name))
                z.write((head + xml).toByteArray(Charsets.UTF_8))
                z.closeEntry()
            }
        }
    }
}
