package com.chordsheet.app

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream

/** Thrown when the user cancels a long import. */
class DownloadCancelled : IOException("הפעולה בוטלה")

/**
 * Where the speech and vocal-separation models come from.
 *
 * - The "full" APK carries every model inside it (assets): they are copied out on first use (ONNX Runtime opens files by path).
 * - The "light" APK carries no models. The user imports one "model pack" zip (settings), which [importZip] unpacks into the app's
 *   private folders - exactly the places the full build copies the models to - so the rest of the app does not care which build it is.
 *
 * Zip layout (folders are not required, files are recognised by name): model/ (transcription), sep/ (vocal separation).
 */
object ModelPack {
    const val ASR_DIR = "asr1"
    const val ASR_ASSET_DIR = "model"
    const val SEP_DIR = "sep"
    const val SEP_ASSET_DIR = "sep"

    val ASR_FILES = listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt")
    val SEP_FILES = listOf("vocals.fp16.onnx", "accompaniment.fp16.onnx")

    const val MISSING_ASR = "חסר מודל התמלול הרגיל. בהגדרות ← חבילת מודלים: ייבאו את קובץ ה-zip עם המודלים"
    const val MISSING_SEP = "חסרים מודלי הפרדת הקול. בהגדרות ← חבילת מודלים: ייבאו את קובץ ה-zip עם המודלים"

    fun asrDir(ctx: Context) = File(ctx.filesDir, ASR_DIR)
    fun sepDir(ctx: Context) = File(ctx.filesDir, SEP_DIR)

    /** True when this APK contains the asset [path]. */
    fun hasAsset(ctx: Context, path: String): Boolean = try {
        ctx.assets.open(path).close()
        true
    } catch (e: IOException) {
        false
    }

    private fun ready(ctx: Context, dir: File, files: List<String>, assetDir: String): Boolean =
        files.all { name ->
            val f = File(dir, name)
            (f.isFile && f.length() > 0) || hasAsset(ctx, "$assetDir/$name")
        }

    fun asrReady(ctx: Context) = ready(ctx, asrDir(ctx), ASR_FILES, ASR_ASSET_DIR)

    fun sepReady(ctx: Context) = ready(ctx, sepDir(ctx), SEP_FILES, SEP_ASSET_DIR)

    /** Short text for the settings row: everything is there, or what is missing. */
    fun status(ctx: Context): String {
        val missing = ArrayList<String>()
        if (!asrReady(ctx)) missing.add("תמלול רגיל")
        if (!sepReady(ctx)) missing.add("הפרדת קול")
        return if (missing.isEmpty()) "הכול מוכן ✓" else "חסר: " + missing.joinToString(", ")
    }

    /** Where a file of the pack goes, and what to call it on screen; null for files that are not models. */
    private fun targetFor(ctx: Context, base: String): Pair<File, String>? {
        if (base in ASR_FILES) return Pair(File(asrDir(ctx), base), "תמלול רגיל")
        if (base in SEP_FILES) return Pair(File(sepDir(ctx), base), "הפרדת קול")
        return null
    }

    /**
     * Unpacks a model-pack zip the user picked. Blocks; call from a worker thread.
     * [stage] gets a short text per model, [progress] gets (bytes written, size of the zip). Returns what was imported.
     */
    fun importZip(ctx: Context, uri: Uri, cancel: () -> Boolean, stage: (String) -> Unit, progress: (Long, Long) -> Unit): List<String> {
        var total = -1L
        try {
            ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { total = it.length }
        } catch (e: Exception) { /* unknown size */ }

        val imported = ArrayList<String>()
        var written = 0L
        var lastReport = 0L
        val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("לא ניתן לקרוא את הקובץ")
        ZipInputStream(BufferedInputStream(input, 1 shl 16)).use { zin ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                if (cancel()) throw DownloadCancelled()
                val entry = zin.nextEntry ?: break
                if (entry.isDirectory) continue
                val base = entry.name.replace('\\', '/').substringAfterLast('/')
                val (target, label) = targetFor(ctx, base) ?: continue

                val folder = target.parentFile ?: continue
                folder.mkdirs()
                val size = entry.size
                if (size > 0) {
                    val need = size + (60L shl 20)
                    val free = folder.usableSpace
                    if (free < need) throw IOException("אין מספיק מקום פנוי בטלפון (צריך עוד כ-" + ((need - free) / 1048576L + 1) + "MB)")
                }

                stage("מייבא $label")
                val part = File(folder, target.name + ".part")
                try {
                    FileOutputStream(part).use { sink ->
                        while (true) {
                            if (cancel()) throw DownloadCancelled()
                            val n = zin.read(buf)
                            if (n < 0) break
                            sink.write(buf, 0, n)
                            written += n
                            val now = System.currentTimeMillis()
                            if (now - lastReport > 300) { lastReport = now; progress(written, total) }
                        }
                    }
                    if (part.length() == 0L) throw IOException("הקובץ $base ריק בחבילה")
                    target.delete()
                    if (!part.renameTo(target)) throw IOException("שמירת $base נכשלה")
                } catch (t: Throwable) {
                    part.delete()
                    throw t
                }
                if (label !in imported) imported.add(label)
            }
        }
        progress(written, total)
        if (imported.isEmpty()) throw IOException("לא נמצאו מודלים בקובץ שנבחר. בחרו את קובץ חבילת המודלים (zip)")
        return imported
    }
}
