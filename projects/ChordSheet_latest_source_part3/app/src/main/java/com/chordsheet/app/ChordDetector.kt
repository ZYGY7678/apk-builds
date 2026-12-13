package com.chordsheet.app

import android.content.Context
import kotlin.math.*

data class ChordSeg(val start: Double, val end: Double, val name: String)

/** Fully offline chord detection: FFT -> chroma -> template matching -> Viterbi smoothing. */
object ChordDetector {
    private const val N = 8192          // window (0.51 s @16k)
    private const val HOP = 2048        // 0.128 s
    private const val SR = 16000
    private const val SWITCH_PENALTY = 0.40

    private val NOTES = arrayOf("C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")

    private class Type(val suffix: String, val iv: IntArray, val w: DoubleArray, val penalty: Double)

    private val TYPES = listOf(
        Type("", intArrayOf(0, 4, 7), doubleArrayOf(1.0, 0.9, 0.8), 0.0),
        Type("m", intArrayOf(0, 3, 7), doubleArrayOf(1.0, 0.9, 0.8), 0.0),
        Type("7", intArrayOf(0, 4, 7, 10), doubleArrayOf(1.0, 0.9, 0.8, 0.6), 0.06),
        Type("m7", intArrayOf(0, 3, 7, 10), doubleArrayOf(1.0, 0.9, 0.8, 0.6), 0.06),
        Type("maj7", intArrayOf(0, 4, 7, 11), doubleArrayOf(1.0, 0.9, 0.8, 0.6), 0.08),
        Type("sus4", intArrayOf(0, 5, 7), doubleArrayOf(1.0, 0.9, 0.8), 0.09),
        Type("sus2", intArrayOf(0, 2, 7), doubleArrayOf(1.0, 0.9, 0.8), 0.11),
        Type("dim", intArrayOf(0, 3, 6), doubleArrayOf(1.0, 0.9, 0.8), 0.09),
    )
    private val S = TYPES.size * 12

    private fun templates(): Array<DoubleArray> = Array(S) { s ->
        val t = TYPES[s / 12]
        val root = s % 12
        val v = DoubleArray(12)
        val harm = intArrayOf(0, 0, 7, 0, 4, 7)   // pitch offsets of harmonics 1..6
        for (k in t.iv.indices) for (h in harm.indices) v[(root + t.iv[k] + harm[h]) % 12] += t.w[k] * 0.6.pow(h)
        center(v)
        v
    }

    private fun center(v: DoubleArray) {
        val m = v.average()
        var n = 0.0
        for (i in v.indices) { v[i] -= m; n += v[i] * v[i] }
        n = sqrt(n)
        if (n > 1e-9) {
            for (i in v.indices) v[i] = v[i] / n
        } else {
            for (i in v.indices) v[i] = 0.0
        }
    }

    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wr = cos(ang); val wi = sin(ang)
            val half = len / 2
            var i = 0
            while (i < n) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until half) {
                    val a = i + k; val b = a + half
                    val vr = re[b] * cr - im[b] * ci
                    val vi = re[b] * ci + im[b] * cr
                    re[b] = re[a] - vr; im[b] = im[a] - vi
                    re[a] += vr; im[a] += vi
                    val ncr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }

    /** Calls [use] with (frequency, magnitude) for every spectral peak, with sub-bin interpolation. */
    private inline fun peaks(x: FloatArray, off: Int, win: DoubleArray, re: DoubleArray, im: DoubleArray, use: (Double, Double) -> Unit) {
        for (i in 0 until N) { re[i] = x[off + i] * win[i]; im[i] = 0.0 }
        fft(re, im)
        val top = 2200 * N / SR
        val m = DoubleArray(top + 2) { sqrt(re[it] * re[it] + im[it] * im[it]) }
        for (k in 55 * N / SR..top) {
            val a = m[k - 1]; val b = m[k]; val c = m[k + 1]
            if (b > a && b >= c && b > 0.05) use((k + 0.5 * (a - c) / (a - 2 * b + c)) * SR / N, b)
        }
    }

    private fun midiOf(f: Double) = 69.0 + 12.0 * ln(f / 440.0) / ln(2.0)

    /**
     * Chord recognition with the BTC neural model (see BtcEngine). If anything goes wrong
     * (model missing, out of memory...) it falls back to the original detector below.
     */
    fun detectSmart(ctx: Context, x: FloatArray, onProgress: (Float) -> Unit): List<ChordSeg> {
        try {
            val engine = ctx.applicationContext.assets.open("btc_majmin.bin").use { BtcEngine.load(it) }
            val segs = engine.detect(x) { p -> onProgress(p) }
            val out = ArrayList<ChordSeg>()
            for (g in segs) {
                if (g.idx >= 24) continue                       // 24 = no chord
                out.add(ChordSeg(g.start, g.end, NOTES[g.idx / 2] + (if (g.idx % 2 == 1) "m" else "")))
            }
            if (out.isNotEmpty()) return out
        } catch (t: Throwable) {
            t.printStackTrace()
        }
        return detect(x, onProgress)
    }

    fun detect(x: FloatArray, onProgress: (Float) -> Unit): List<ChordSeg> {
        if (x.size < N) return emptyList()
        val nFrames = (x.size - N) / HOP + 1
        val win = DoubleArray(N) { 0.5 - 0.5 * cos(2.0 * PI * it / (N - 1)) }
        val re = DoubleArray(N)
        val im = DoubleArray(N)

        // 1. estimate how far the recording is tuned from A=440
        var sx = 0.0; var sy = 0.0
        for (fi in 0 until nFrames step 10) peaks(x, fi * HOP, win, re, im) { f, mag ->
            val a = 2 * PI * midiOf(f)
            sx += sqrt(mag) * cos(a); sy += sqrt(mag) * sin(a)
        }
        val tune = atan2(sy, sx) / (2 * PI)

        // 2. treble chroma + bass chroma from peaks only
        val chroma = Array(nFrames) { DoubleArray(12) }
        val bass = Array(nFrames) { DoubleArray(12) }
        val energy = DoubleArray(nFrames)
        for (fi in 0 until nFrames) {
            peaks(x, fi * HOP, win, re, im) { f, mag ->
                val m = midiOf(f) - tune
                val n = m.roundToInt()
                val w = sqrt(mag) * (1.0 - abs(m - n))
                val pc = ((n % 12) + 12) % 12
                if (f <= 250.0) bass[fi][pc] += w
                if (f >= 100.0) chroma[fi][pc] += w
            }
            energy[fi] = chroma[fi].sum() + bass[fi].sum()
            if (fi % 100 == 0) onProgress(fi.toFloat() / nFrames * 0.8f)
        }
        val maxE = energy.maxOrNull() ?: 0.0

        // 3. estimate the key (Krumhansl profiles), as its relative major
        val total12 = DoubleArray(12) { p -> chroma.sumOf { it[p] } }
        center(total12)
        val major = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
        val minor = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)
        center(major); center(minor)
        var key = 0; var keyScore = -9.0
        for (r in 0 until 12) {
            var a = 0.0; var b = 0.0
            for (p in 0 until 12) { a += total12[(p + r) % 12] * major[p]; b += total12[(p + r) % 12] * minor[p] }
            if (a > keyScore) { keyScore = a; key = r }
            if (b > keyScore) { keyScore = b; key = (r + 3) % 12 }
        }
        val scale = intArrayOf(0, 2, 4, 5, 7, 9, 11)
        val bonus = DoubleArray(S) { s ->
            if (TYPES[s / 12].iv.all { ((s % 12 + it - key + 12) % 12) in scale }) 0.07 else 0.0
        }

        // 4. median filter (removes drum hits)
        val buf = DoubleArray(5)
        fun median(src: Array<DoubleArray>) = Array(nFrames) { fi ->
            DoubleArray(12) { p ->
                for (d in 0 until 5) buf[d] = src[(fi + d - 2).coerceIn(0, nFrames - 1)][p]
                buf.sort()
                buf[2]
            }
        }
        val fc = median(chroma)
        val fb = median(bass)

        // 5. one observation per beat, so chords change on the beat
        val cuts = cutPoints(x)
        val nSeg = cuts.size - 1
        val segBass = Array(nSeg) { DoubleArray(12) }
        val weight = DoubleArray(nSeg)
        val tpl = templates()
        val sim = Array(nSeg) { g ->
            val f0 = ((cuts[g] - N / 2 + HOP - 1) / HOP).coerceIn(0, nFrames - 1)
            val f1 = ((cuts[g + 1] - 1 - N / 2) / HOP).coerceIn(f0, nFrames - 1)
            val c = DoubleArray(12)
            var loud = 0.0
            for (f in f0..f1) {
                loud += energy[f]
                for (p in 0 until 12) { c[p] += fc[f][p]; segBass[g][p] += fb[f][p] }
            }
            weight[g] = (cuts[g + 1] - cuts[g]).toDouble() / HOP
            val silent = loud / (f1 - f0 + 1) < maxE * 0.02
            if (silent) java.util.Arrays.fill(c, 0.0) else center(c)
            val bm = max(segBass[g].maxOrNull() ?: 0.0, 1e-9)
            DoubleArray(S) { s ->
                var d = 0.0
                for (p in 0 until 12) d += c[p] * tpl[s][p]
                if (!silent) d += 0.25 * segBass[g][s % 12] / bm + bonus[s]
                (d - TYPES[s / 12].penalty) * weight[g]
            }
        }
        onProgress(0.9f)

        // 6. two passes: chords that the song really uses get a small boost in the second
        var path = viterbi(sim)
        val usage = DoubleArray(S)
        val totalW = weight.sum()
        for (g in 0 until nSeg) usage[path[g]] += weight[g] / totalW
        for (g in 0 until nSeg) for (s in 0 until S) sim[g][s] += min(0.08, usage[s] * 0.5) * weight[g]
        path = viterbi(sim)
        onProgress(1f)

        // 7. merge beats, add slash chords when the bass clearly plays the 3rd or 5th
        val segs = ArrayList<ChordSeg>()
        var first = 0
        for (g in 1..nSeg) {
            if (g < nSeg && path[g] == path[first]) continue
            val s = path[first]
            val root = s % 12
            val b = DoubleArray(12) { p -> (first until g).sumOf { segBass[it][p] } }
            var low = root
            for (iv in TYPES[s / 12].iv) {
                val p = (root + iv) % 12
                if ((iv == 3 || iv == 4 || iv == 7) && b[p] > b[low] && b[p] > b[root] * 1.6) low = p
            }
            val slash = if (low == root) "" else "/" + NOTES[low]
            segs.add(ChordSeg(cuts[first].toDouble() / SR, cuts[g].toDouble() / SR, NOTES[root] + TYPES[s / 12].suffix + slash))
            first = g
        }
        return segs
    }

    private fun viterbi(sim: Array<DoubleArray>): IntArray {
        val n = sim.size
        val back = Array(n) { ByteArray(S) }
        var prev = sim[0].copyOf()
        for (t in 1 until n) {
            var bi = 0
            for (s in 1 until S) if (prev[s] > prev[bi]) bi = s
            val sw = prev[bi] - SWITCH_PENALTY
            val cur = DoubleArray(S)
            for (s in 0 until S) {
                if (prev[s] >= sw) { cur[s] = prev[s] + sim[t][s]; back[t][s] = s.toByte() }
                else { cur[s] = sw + sim[t][s]; back[t][s] = bi.toByte() }
            }
            prev = cur
        }
        val path = IntArray(n)
        for (s in 1 until S) if (prev[s] > prev[path[n - 1]]) path[n - 1] = s
        for (t in n - 1 downTo 1) path[t - 1] = back[t][path[t]].toInt()
        return path
    }

    /** Beat positions (in samples): onset envelope -> tempo -> dynamic-programming beat tracking. */
    private fun beats(x: FloatArray): List<Int> {
        val h = 512
        val n = (x.size - 1024) / h
        if (n < 64) return emptyList()
        val e = DoubleArray(n) { i ->
            var sum = 0.0
            for (j in i * h + 1 until i * h + 1024) { val v = (x[j] - x[j - 1]).toDouble(); sum += v * v }
            ln(1.0 + 100.0 * sum)
        }
        val o = DoubleArray(n) { if (it == 0) 0.0 else max(0.0, e[it] - e[it - 1]) }
        val sd = max(sqrt(o.sumOf { it * it } / n), 1e-9)
        for (i in 0 until n) o[i] = o[i] / sd
        val period = (10..31).maxByOrNull { lag ->
            var sum = 0.0
            for (i in lag until n) sum += o[i] * o[i - lag]
            val oct = ln(lag / 15.6) / ln(2.0)
            sum / (n - lag) * exp(-0.5 * oct * oct)
        } ?: 16
        val score = DoubleArray(n)
        val from = IntArray(n) { -1 }
        for (i in 0 until n) {
            var best = 0.0
            for (j in max(0, i - 2 * period)..(i - period / 2)) {
                val l = ln((i - j).toDouble() / period)
                val v = score[j] - 100.0 * l * l
                if (v > best) { best = v; from[i] = j }
            }
            score[i] = o[i] + best
        }
        var i = (n - period until n).maxByOrNull { score[it] } ?: (n - 1)
        val out = ArrayList<Int>()
        while (i >= 0) { out.add(i * h + 768); i = from[i] }
        out.reverse()
        return out
    }

    /** Segment borders: the beats, with long gaps split and tiny pieces merged. */
    private fun cutPoints(x: FloatArray): IntArray {
        val cuts = arrayListOf(0)
        for (b in beats(x) + x.size) {
            while (b - cuts.last() > SR * 3 / 2) cuts.add(cuts.last() + SR / 2)
            if (b - cuts.last() >= SR / 5) cuts.add(b)
        }
        if (cuts.size == 1) cuts.add(x.size) else cuts[cuts.size - 1] = x.size
        return cuts.toIntArray()
    }
}
