package com.chordsheet.app

import android.net.Uri
import org.json.JSONObject
import java.io.File
import kotlin.system.exitProcess

/**
 * Headless end-to-end check of the desktop engine layer (no UI):
 *   decode (ffmpeg) -> BtcEngine chords -> [separation -> transcription when the models are there] -> SheetBuilder -> Library / Exporter / Tone.
 * usage: HeadlessTest <audio file> [--accurate]      (CHORDSHEET_HOME = data folder, models in asr1\ and sep\ inside it)
 */
fun main(args: Array<String>) {
    if (args.isEmpty()) { println("usage: HeadlessTest <audio file> [--accurate]"); exitProcess(2) }
    val accurate = "--accurate" in args
    val ctx = DesktopEnv.context()
    val uri = Uri.fromFile(File(args[0]))
    var failed = false
    fun step(name: String, body: () -> Unit) {
        val t0 = System.currentTimeMillis()
        try { body(); println("PASS $name (${System.currentTimeMillis() - t0} ms)") }
        catch (t: Throwable) { failed = true; println("FAIL $name: $t"); t.printStackTrace(System.out) }
    }

    println("home = ${ctx.filesDir}, ffmpeg = ${DesktopEnv.ffmpeg()}")
    println("models: " + ModelPack.status(ctx))

    var audio = FloatArray(0)
    step("decode 16k mono") {
        audio = AudioDecoder.decode(ctx, uri) { }
        println("  ${audio.size} samples = ${"%.1f".format(audio.size / 16000.0)} s")
        check(audio.size > 16000)
    }

    var chords: List<ChordSeg> = emptyList()
    step("chords (original BtcEngine)") {
        chords = ChordDetector.detectSmart(ctx, audio) { }
        println("  ${chords.size} segments: " + chords.take(8).joinToString { "${it.name}@${"%.1f".format(it.start)}" })
        check(chords.isNotEmpty())
    }

    var asrAudio = audio
    if (accurate && VocalSeparation.available(ctx)) step("vocal separation (ozer.dll + onnxruntime.dll)") {
        val wav = VocalSeparation.separate(ctx, uri, uri.toString()) { }
        println("  vocals.wav ${wav.length()} bytes")
        check(wav.length() > 44)
        asrAudio = VocalSeparation.toMono16k(wav) { }
        check(asrAudio.isNotEmpty())
        val acc = VocalSeparation.accompaniment(ctx, uri, uri.toString(), wav) { }
        check(acc.length() > 44)
    } else println("SKIP vocal separation (not requested or models missing)")

    var words: List<Word> = emptyList()
    if (ModelPack.asrReady(ctx)) step("lyrics transcription (ozer.dll + ivrit zipformer)") {
        val tr = LyricsTranscriber(ctx)
        try { words = tr.transcribe(asrAudio) { }; tr.warning?.let { println("  warning: $it") } } finally { tr.release() }
        println("  ${words.size} words: " + words.take(10).joinToString(" ") { it.text })
    } else println("SKIP transcription (model missing)")

    var lines: List<SheetLine> = emptyList()
    step("SheetBuilder") {
        // a real transcription when there is one, otherwise made-up Hebrew words so the rest of the chain is exercised
        val w = words.ifEmpty { listOf("שלום", "עולם", "זה", "שיר", "ניסיון", "לדף", "אקורדים").mapIndexed { i, t -> Word(t, 1.0 + i * 0.6, 1.4 + i * 0.6) } }
        lines = SheetBuilder.build(w, chords, audio.size / 16000.0)
        println("  ${lines.size} lines; ChordPro:\n" + SheetBuilder.toChordPro(lines).lines().take(4).joinToString("\n") { "    $it" })
        check(lines.isNotEmpty())
    }

    step("Library save/list/load") {
        val data = JSONObject().put("lines", Library.linesToJson(lines)).put("chords", Library.segsToJson(chords))
        Library.save(ctx, Library.SHEET, "בדיקה", "test", data, uri, null)
        check(Library.list(ctx).any { it.name == "בדיקה" })
        val back = Library.linesFromJson(Library.data(ctx, Library.SHEET, "בדיקה")!!.getJSONArray("lines"))
        check(back.size == lines.size)
        check(Library.audio(ctx, Library.SHEET, "בדיקה") != null)
        Library.delete(ctx, Library.SHEET, "בדיקה")
    }

    step("Settings (properties file)") {
        Settings.setBool(ctx, "light", true); Settings.setInt(ctx, "fontIdx", 3)
        check(Settings.light(ctx) && Settings.fontIdx(ctx) == 3)
        Settings.reset(ctx)
        check(!Settings.light(ctx))
    }

    step("Exporter docx + pdf (Hebrew)") {
        val shown = ChordTools.apply(lines, 2, 0)
        val d = java.io.ByteArrayOutputStream(); Exporter.docx(shown, d)
        val p = java.io.ByteArrayOutputStream(); Exporter.pdf(shown, p)
        println("  docx ${d.size()} bytes, pdf ${p.size()} bytes")
        check(d.size() > 200 && p.size() > 1000)
        File(ctx.cacheDir, "test.pdf").writeBytes(p.toByteArray())
    }

    step("Tone +2 (ffmpeg pitch shift)") {
        val out = File(ctx.cacheDir, "tone.wav")
        Tone.render(File(args[0]), 2, out)
        println("  tone.wav ${out.length()} bytes")
        check(out.length() > 44)
    }

    println(if (failed) "HEADLESS_FAILED" else "HEADLESS_OK")
    exitProcess(if (failed) 1 else 0)
}
