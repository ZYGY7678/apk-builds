package com.chordsheet.app

/** Transposing, simplifying and "easy to play" key selection. */
object ChordTools {
    private val NOTES = arrayOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    val LEVELS = arrayOf("מלא", "בינוני", "בסיסי")
    private val OPEN = setOf("C", "A", "G", "E", "D", "Am", "Em", "Dm")

    fun convert(name: String, shift: Int, level: Int): String {
        val cut = name.indexOf('/')
        if (cut >= 0) {
            val chord = convert(name.substring(0, cut), shift, level)
            return if (level > 0) chord else chord + "/" + convert(name.substring(cut + 1), shift, 0)
        }
        val len = if (name.length > 1 && (name[1] == '#' || name[1] == 'b')) 2 else 1
        val root = NOTES.indexOf(name.substring(0, len))
        if (root < 0) return name
        var q = name.substring(len)
        if (level == 1) q = when (q) { "maj7", "sus4", "sus2" -> ""; else -> q }
        if (level == 2) q = if (q == "m" || q == "m7" || q == "dim") "m" else ""
        return NOTES[((root + shift) % 12 + 12) % 12] + q
    }

    fun apply(lines: List<SheetLine>, shift: Int, level: Int): List<SheetLine> = lines.map { line ->
        var last = ""
        line.copy(words = line.words.map { w ->
            val out = ArrayList<String>()
            for (c in w.chords) {
                val n = convert(c, shift, level)
                if (n != last) { out.add(n); last = n }
            }
            SheetWord(w.text, out, w.start, w.end)
        }.filter { it.text.isNotEmpty() || it.chords.isNotEmpty() })
    }

    /** Shift (-5..6) that yields the most open-position chords. */
    fun easiestShift(lines: List<SheetLine>): Int {
        val all = lines.flatMap { l -> l.words.flatMap { it.chords } }
        return listOf(0, -1, 1, -2, 2, -3, 3, -4, 4, -5, 5, 6)
            .maxByOrNull { s -> all.count { convert(it, s, 2) in OPEN } } ?: 0
    }
}
