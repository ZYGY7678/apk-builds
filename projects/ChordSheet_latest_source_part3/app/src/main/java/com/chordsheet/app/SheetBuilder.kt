package com.chordsheet.app

import kotlin.math.max
import kotlin.math.min

data class SheetWord(val text: String, val chords: List<String>, val start: Double, val end: Double)

/** [kind]: lyrics line, instrumental section (chords one by one) or a section header (verse / chorus...). */
data class SheetLine(val words: List<SheetWord>, val kind: Int = LYRICS) {
    val start: Double get() = words.firstOrNull()?.start ?: 0.0
    val end: Double get() = words.lastOrNull()?.end ?: 0.0

    companion object {
        const val LYRICS = 0
        const val INSTR = 1
        const val SECTION = 2
    }
}

/** Trailing/leading punctuation of a Hebrew word would land on the wrong side in an LTR paint: pin the direction. */
fun bidi(s: String): String =
    if (s.isNotEmpty() && (!s.first().isLetterOrDigit() || !s.last().isLetterOrDigit())) "\u200F" + s + "\u200F" else s

/** Merges timed words + timed chords into a chord sheet. */
object SheetBuilder {
    private const val LINE_GAP = 1.1       // seconds of silence that start a new line
    private const val MAX_WORDS = 9
    private const val MIN_SOFT = 3         // a comma ends a line only after at least this many words
    private const val MIN_CHORD = 0.35     // ignore chords shorter than this inside a line
    private const val INSTR_MIN = 3.0      // gap that counts as an instrumental section
    private const val BLOCK_GAP = 2.4      // gap that starts a new section (verse / chorus)
    private const val SOFT_BLOCK_GAP = 1.5 // ... or this one after a full stop

    private fun core(t: String) = t.trimEnd('"', '\'', ')', '»', '”', ' ')
    private fun hard(t: String): Boolean = core(t).lastOrNull()?.let { it in ".?!…׃" } ?: false
    private fun soft(t: String): Boolean = core(t).lastOrNull()?.let { it in ",;:–" } ?: false

    /** Punctuation-only "words" are glued to the word before them. */
    private fun normalize(src: List<Word>): List<Word> {
        val out = ArrayList<Word>()
        for (w in src) {
            val t = w.text.trim()
            if (t.isEmpty()) continue
            if (t.none { it.isLetterOrDigit() }) {
                val p = out.lastOrNull() ?: continue
                out[out.size - 1] = Word(p.text + t, p.start, max(p.end, w.end))
            } else out.add(Word(t, w.start, w.end))
        }
        return out
    }

    /** Sentences follow the transcriber's punctuation (full stop = end, comma = pause); no dangling half lines. */
    private fun splitLines(words: List<Word>): List<List<Word>> {
        val groups = ArrayList<MutableList<Word>>()
        var cur = ArrayList<Word>()
        for (w in words) {
            if (cur.isNotEmpty()) {
                val last = cur.last()
                val brk = w.start - last.end > LINE_GAP || cur.size >= MAX_WORDS || hard(last.text) ||
                    (soft(last.text) && cur.size >= MIN_SOFT)
                if (brk) { groups.add(cur); cur = ArrayList() }
            }
            cur.add(w)
        }
        if (cur.isNotEmpty()) groups.add(cur)

        // a fragment of up to 2 words joins the line before it (or the one after it)
        val res = ArrayList<MutableList<Word>>()
        for (g in groups) {
            val p = res.lastOrNull()
            if (p != null && g.size <= 2 && !hard(p.last().text) && g.first().start - p.last().end <= LINE_GAP &&
                p.size + g.size <= MAX_WORDS + 2) p.addAll(g) else res.add(g)
        }
        var i = 0
        while (i < res.size - 1) {
            val g = res[i]
            val n = res[i + 1]
            if (g.size <= 2 && !hard(g.last().text) && n.first().start - g.last().end <= LINE_GAP && g.size + n.size <= MAX_WORDS + 2) {
                n.addAll(0, g)
                res.removeAt(i)
            } else i++
        }
        return res
    }

    fun build(rawWords: List<Word>, chords: List<ChordSeg>, duration: Double): List<SheetLine> {
        val words = normalize(rawWords)
        if (words.isEmpty()) return chordsOnly(chords)

        fun between(a: Double, b: Double) = chords.filter { it.end > a && it.start < b }

        fun instrumental(label: String, a: Double, b: Double): SheetLine? {
            if (b - a < INSTR_MIN) return null
            val names = ArrayList<ChordSeg>()
            for (c in between(a, b)) {
                if (min(c.end, b) - max(c.start, a) < 0.5) continue
                if (names.lastOrNull()?.name != c.name) names.add(c)
            }
            if (names.isEmpty()) return null
            return SheetLine(listOf(SheetWord(label, emptyList(), a, a)) +
                names.map { SheetWord("", listOf(it.name), max(it.start, a), min(it.end, b)) }, SheetLine.INSTR)
        }

        fun toLine(g: List<Word>): SheetLine {
            val ls = g.first().start
            val le = g.last().end
            val lists = List(g.size) { ArrayList<String>() }
            var lastName: String? = null
            for (c in between(ls, le)) {
                if (min(c.end, le) - max(c.start, ls) < MIN_CHORD) continue
                val anchor = max(c.start, ls)
                val idx = g.indexOfLast { it.start <= anchor + 0.25 }.coerceAtLeast(0)
                if (c.name != lastName) {
                    lists[idx].add(c.name)
                    lastName = c.name
                }
            }
            return SheetLine(g.mapIndexed { i, w -> SheetWord(w.text, lists[i], w.start, w.end) })
        }

        val lines = splitLines(words).map { toLine(it) }

        // sections: a long silence (usually an instrumental break) starts a new one
        val blocks = ArrayList<MutableList<SheetLine>>()
        for ((i, ln) in lines.withIndex()) {
            if (i == 0) { blocks.add(arrayListOf(ln)); continue }
            val prev = lines[i - 1]
            val gap = ln.start - prev.end
            val cur = blocks.last()
            if (gap >= BLOCK_GAP || (gap >= SOFT_BLOCK_GAP && hard(prev.words.last().text) && cur.size >= 3)) blocks.add(arrayListOf(ln))
            else cur.add(ln)
        }
        val labels = labelBlocks(blocks)

        val out = ArrayList<SheetLine>()
        var prevEnd = 0.0
        for ((bi, b) in blocks.withIndex()) {
            instrumental(if (bi == 0) "מנגינה (פתיחה):" else "מנגינה:", prevEnd, b.first().start)?.let { out.add(it) }
            out.add(SheetLine(listOf(SheetWord(labels[bi], emptyList(), b.first().start, b.first().start)), SheetLine.SECTION))
            out.addAll(b)
            prevEnd = b.last().end
        }
        instrumental("מנגינה (סיום):", prevEnd, duration)?.let { out.add(it) }
        return out
    }

    // ---- verse / chorus detection: a section that comes back (same words and/or same chords) is the chorus ----

    private fun terms(b: List<SheetLine>): Set<String> =
        b.flatMap { it.words }.map { w -> w.text.filter { it.isLetter() } }.filter { it.length >= 3 }.toSet()

    private fun bigrams(b: List<SheetLine>): Set<String> {
        val seq = ArrayList<String>()
        for (l in b) for (w in l.words) for (c in w.chords) if (seq.lastOrNull() != c) seq.add(c)
        val out = HashSet<String>()
        for (i in 0 until seq.size - 1) out.add(seq[i] + ">" + seq[i + 1])
        return out
    }

    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.count { it in b }
        return inter.toDouble() / (a.size + b.size - inter)
    }

    private fun labelBlocks(blocks: List<List<SheetLine>>): List<String> {
        val n = blocks.size
        val tx = blocks.map { terms(it) }
        val ch = blocks.map { bigrams(it) }
        fun repeated(i: Int, j: Int): Boolean {
            val t = jaccard(tx[i], tx[j])
            val c = jaccard(ch[i], ch[j])
            return t >= 0.45 || (t >= 0.25 && c >= 0.6)
        }
        val groups = ArrayList<MutableList<Int>>()
        for (i in 0 until n) {
            val g = groups.firstOrNull { grp -> grp.any { repeated(it, i) } }
            if (g != null) g.add(i) else groups.add(arrayListOf(i))
        }
        val chorus = groups.filter { it.size >= 2 }
            .maxWithOrNull(compareBy<MutableList<Int>>({ it.size }, { g -> g.sumOf { blocks[it].size } }))
        val labels = ArrayList<String>()
        var verse = 0
        var bridge = false
        var seenChorus = false
        for (i in 0 until n) {
            val inChorus = chorus != null && i in chorus
            if (inChorus) { labels.add("פזמון"); seenChorus = true }
            else if (!bridge && chorus != null && seenChorus && verse >= 2 && n >= 5 && i >= n * 0.6 &&
                groups.first { i in it }.size == 1) { labels.add("גשר"); bridge = true }
            else { verse++; labels.add("בית $verse") }
        }
        return labels
    }

    private fun chordsOnly(chords: List<ChordSeg>): List<SheetLine> {
        val merged = ArrayList<ChordSeg>()
        for (c in chords) {
            val p = merged.lastOrNull()
            if (p != null && p.name == c.name) merged[merged.size - 1] = ChordSeg(p.start, c.end, c.name)
            else merged.add(c)
        }
        return merged.chunked(8).map { row -> SheetLine(row.map { SheetWord("", listOf(it.name), it.start, it.end) }) }
    }

    /** ChordPro-style text: [Am]word [G]word, sections as {comment: ...} */
    fun toChordPro(lines: List<SheetLine>): String = lines.joinToString("\n") { line ->
        if (line.kind == SheetLine.SECTION) "{comment: " + (line.words.firstOrNull()?.text ?: "") + "}"
        else line.words.joinToString(" ") { w -> w.chords.joinToString("") { "[$it]" } + w.text }
    }
}
