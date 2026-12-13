package com.chordsheet.app

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import java.io.File
import java.io.OutputStream
import java.text.Bidi
import kotlin.math.max

/**
 * PDF export for the desktop (replaces android.graphics.pdf.PdfDocument in Exporter.pdf).
 * Same layout as the original: A4, margin 36, words 14pt, chords 12pt above each word, flowing right-to-left.
 */
object DesktopPdf {
    private const val W = 595f
    private const val H = 842f
    private const val PAD = 36f
    private const val WS = 14f
    private const val CS = 12f

    private fun fontFile(): File {
        val win = System.getenv("WINDIR") ?: "C:\\Windows"
        val candidates = listOf(
            "$win\\Fonts\\arial.ttf", "$win\\Fonts\\tahoma.ttf", "$win\\Fonts\\segoeui.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
        )
        return candidates.map { File(it) }.firstOrNull { it.isFile } ?: throw IllegalStateException("לא נמצא פונט עם עברית ליצירת PDF")
    }

    /** Logical Hebrew -> visual order (PDF text is drawn left to right), Latin/digit runs stay as they are. */
    private fun visual(s0: String): String {
        val s = s0.filter { it != '\u200F' && it != '\u200E' }
        if (s.none { it in '\u0590'..'\u05FF' }) return s
        val b = Bidi(s, Bidi.DIRECTION_RIGHT_TO_LEFT)
        val n = b.runCount
        val levels = ByteArray(n) { b.getRunLevel(it).toByte() }
        val order = Array<Any>(n) { it }
        Bidi.reorderVisually(levels, 0, order, 0, n)
        val sb = StringBuilder()
        for (o in order) {
            val i = o as Int
            val part = s.substring(b.getRunStart(i), b.getRunLimit(i))
            if (levels[i].toInt() % 2 == 1) for (ch in part.reversed()) sb.append(when (ch) { '(' -> ')'; ')' -> '('; '[' -> ']'; ']' -> '['; else -> ch })
            else sb.append(part)
        }
        return sb.toString()
    }

    private fun safe(s: String) = s.filter { it.code in 0x20..0x7E || it in '\u0590'..'\u05FF' || it in '\u2010'..'\u201F' || it == '…' }

    private fun width(f: PDFont, s: String, size: Float) = f.getStringWidth(s) / 1000f * size

    private class Cell(val text: String, val chord: String, val right: Float, val y: Float)

    fun write(lines: List<SheetLine>, out: OutputStream) {
        val doc = PDDocument()
        try {
            val font = PDType0Font.load(doc, fontFile())
            val wSp = WS * 1.2f
            val cSp = CS * 1.2f
            val rowH = cSp + wSp + WS * 0.2f
            val gap = WS * 0.6f

            // same flow as layoutSheet()
            val cells = ArrayList<Cell>()
            var y = PAD
            for (line in lines) {
                if (line.kind == SheetLine.SECTION) y += WS * 0.5f
                var x = W - PAD
                for (w in line.words) {
                    val chord = safe(w.chords.asReversed().joinToString("  "))
                    val shown = safe(visual(w.text))
                    val cw = max(width(font, shown, WS), width(font, chord, CS))
                    if (x - cw < PAD && x != W - PAD) { x = W - PAD; y += rowH }
                    cells.add(Cell(shown, chord, x, y))
                    x -= cw + gap
                }
                y += rowH + WS * 0.7f
            }

            var page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            var cs = PDPageContentStream(doc, page)
            var offset = 0f
            fun text(s: String, size: Float, right: Float, top: Float, r: Int, g: Int, b: Int) {
                if (s.isEmpty()) return
                cs.beginText()
                cs.setFont(font, size)
                cs.setNonStrokingColor(r, g, b)
                cs.newLineAtOffset(right - width(font, s, size), H - top)
                cs.showText(s)
                cs.endText()
            }
            for (c in cells) {
                if (c.y - offset + rowH > H - PAD) {
                    cs.close()
                    page = PDPage(PDRectangle.A4)
                    doc.addPage(page)
                    cs = PDPageContentStream(doc, page)
                    offset = c.y - PAD
                }
                val top = c.y - offset
                text(c.chord, CS, c.right, top + CS * 0.9f, 0x5B, 0x4B, 0xE1)
                text(c.text, WS, c.right, top + cSp + WS * 0.9f, 0x1F, 0x23, 0x37)
            }
            cs.close()
            doc.save(out)
        } finally {
            doc.close()
        }
    }
}
