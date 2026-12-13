package com.chordsheet.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saved results, by type and by song name: filesDir/library/<type>/<name>/ holds data.json (the result),
 * meta.json (name, engine, date) and the audio to play (the original song, or the backing track for karaoke).
 */
object Library {
    const val SHEET = "sheet"
    const val KARAOKE = "karaoke"
    const val CHORDS = "chords"
    val KINDS = listOf(KARAOKE, SHEET, CHORDS)

    fun kindTitle(kind: String) = when (kind) {
        SHEET -> "דף אקורדים"
        KARAOKE -> "קריוקי"
        else -> "אקורדים בלבד"
    }

    class Entry(val kind: String, val name: String, val engine: String, val savedAt: Long)

    private fun root(ctx: Context) = File(ctx.filesDir, "library")

    fun safe(name: String): String {
        val s = name.trim().map { if (it in "\\/:*?\"<>|\n\r\t") '_' else it }.joinToString("")
        return (if (s.isEmpty()) "song" else s).take(80)
    }

    private fun dir(ctx: Context, kind: String, name: String) = File(File(root(ctx), kind), safe(name))

    fun exists(ctx: Context, kind: String, name: String) = File(dir(ctx, kind, name), "data.json").exists()

    fun displayName(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    private fun ext(displayName: String?): String =
        displayName?.substringAfterLast('.', "")?.takeIf { it.length in 1..5 } ?: "mp3"

    fun list(ctx: Context): List<Entry> {
        val out = ArrayList<Entry>()
        for (kind in KINDS) {
            val dirs = File(root(ctx), kind).listFiles() ?: continue
            for (d in dirs) {
                val meta = File(d, "meta.json")
                if (!meta.exists() || !File(d, "data.json").exists()) continue
                try {
                    val j = JSONObject(meta.readText())
                    out.add(Entry(kind, j.getString("name"), j.optString("engine", ""), j.optLong("saved", 0L)))
                } catch (e: Exception) {
                    // damaged entry - skipped
                }
            }
        }
        out.sortByDescending { it.savedAt }
        return out
    }

    /** Saves [data]; the playable audio is [backing] when there is one, else a copy of [source]. Replaces an older save of the same name. */
    fun save(ctx: Context, kind: String, name: String, engine: String, data: JSONObject, source: Uri?, backing: File?) {
        val d = dir(ctx, kind, name)
        val tmp = File(d.parentFile, d.name + ".tmp")
        tmp.deleteRecursively()
        tmp.mkdirs()
        File(tmp, "data.json").writeText(data.toString())
        if (backing != null && backing.exists()) {
            backing.copyTo(File(tmp, "backing.wav"), true)
        } else if (source != null) {
            val e = ext(displayName(ctx, source))
            ctx.contentResolver.openInputStream(source)?.use { input ->
                File(tmp, "audio.$e").outputStream().use { input.copyTo(it) }
            }
        }
        File(tmp, "meta.json").writeText(JSONObject().put("name", name).put("engine", engine).put("saved", System.currentTimeMillis()).toString())
        d.deleteRecursively()
        if (!tmp.renameTo(d)) throw IllegalStateException("השמירה נכשלה")
    }

    fun data(ctx: Context, kind: String, name: String): JSONObject? = try {
        JSONObject(File(dir(ctx, kind, name), "data.json").readText())
    } catch (e: Exception) {
        null
    }

    fun audio(ctx: Context, kind: String, name: String): File? =
        dir(ctx, kind, name).listFiles()?.firstOrNull { it.name.startsWith("audio.") && it.length() > 0 }

    fun backing(ctx: Context, kind: String, name: String): File? =
        File(dir(ctx, kind, name), "backing.wav").takeIf { it.exists() && it.length() > 44 }

    fun delete(ctx: Context, kind: String, name: String) {
        dir(ctx, kind, name).deleteRecursively()
    }

    // ---- JSON ----

    fun linesToJson(lines: List<SheetLine>): JSONArray {
        val a = JSONArray()
        for (l in lines) {
            val ws = JSONArray()
            for (w in l.words) {
                val c = JSONArray()
                for (x in w.chords) c.put(x)
                ws.put(JSONObject().put("t", w.text).put("c", c).put("s", w.start).put("e", w.end))
            }
            a.put(JSONObject().put("k", l.kind).put("w", ws))
        }
        return a
    }

    fun linesFromJson(a: JSONArray): List<SheetLine> {
        val out = ArrayList<SheetLine>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val ws = o.getJSONArray("w")
            val words = ArrayList<SheetWord>()
            for (j in 0 until ws.length()) {
                val w = ws.getJSONObject(j)
                val c = w.getJSONArray("c")
                val chords = ArrayList<String>()
                for (k in 0 until c.length()) chords.add(c.getString(k))
                words.add(SheetWord(w.getString("t"), chords, w.getDouble("s"), w.getDouble("e")))
            }
            out.add(SheetLine(words, o.optInt("k", 0)))
        }
        return out
    }

    fun segsToJson(segs: List<ChordSeg>): JSONArray {
        val a = JSONArray()
        for (s in segs) a.put(JSONObject().put("s", s.start).put("e", s.end).put("n", s.name))
        return a
    }

    fun segsFromJson(a: JSONArray): List<ChordSeg> {
        val out = ArrayList<ChordSeg>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(ChordSeg(o.getDouble("s"), o.getDouble("e"), o.getString("n")))
        }
        return out
    }
}
