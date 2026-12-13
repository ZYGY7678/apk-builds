package com.chordsheet.app

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * First-run model download. Reads the same manifest as windows/scripts/fetch_models.py (models.json, bundled as a resource)
 * and puts the files where the original code looks for them: ModelPack.asrDir / ModelPack.sepDir.
 * `.part` files, resume (HTTP Range), retries, SHA-256 check (when the manifest has the hash), cancel (throws DownloadCancelled).
 */
object ModelDownloader {
    private val manifest: JSONObject by lazy {
        val s = ModelDownloader::class.java.classLoader.getResourceAsStream("models.json") ?: throw IOException("models.json חסר")
        JSONObject(s.use { it.readBytes().toString(Charsets.UTF_8) })
    }

    /** "asr" and/or "sep" that are not on disk yet (ModelPack decides). */
    fun missing(ctx: Context): List<String> {
        val m = ArrayList<String>()
        if (!ModelPack.asrReady(ctx)) m.add("asr")
        if (!ModelPack.sepReady(ctx)) m.add("sep")
        return m
    }

    /**
     * Downloads what is missing among [which] ("asr", "sep"). Blocks; call from a worker thread.
     * [stage] gets a short text, [progress] gets (bytes so far, total or -1) of the current file.
     */
    fun download(ctx: Context, which: Collection<String>, cancel: () -> Boolean, stage: (String) -> Unit, progress: (Long, Long) -> Unit) {
        if ("asr" in which && !ModelPack.asrReady(ctx)) downloadAsr(ctx, cancel, stage, progress)
        if ("sep" in which && !ModelPack.sepReady(ctx)) downloadSep(ctx, cancel, stage, progress)
    }

    private fun downloadAsr(ctx: Context, cancel: () -> Boolean, stage: (String) -> Unit, progress: (Long, Long) -> Unit) {
        val a = manifest.getJSONObject("asr")
        val base = a.getString("base_url").trimEnd('/')
        val hashes = a.optJSONObject("sha256") ?: JSONObject()
        val dir = ModelPack.asrDir(ctx)
        val files = a.getJSONArray("files")
        for (i in 0 until files.length()) {
            val name = files.getString(i)
            val target = File(dir, name)
            if (target.isFile && target.length() > 0) continue
            stage("מוריד מודל תמלול ($name)")
            fetch("$base/$name", target, hashes.optString(name, ""), cancel, progress)
        }
    }

    private fun downloadSep(ctx: Context, cancel: () -> Boolean, stage: (String) -> Unit, progress: (Long, Long) -> Unit) {
        val s = manifest.getJSONObject("sep")
        val hashes = s.getJSONObject("sha256")
        val dir = ModelPack.sepDir(ctx)
        dir.mkdirs()
        val work = File(dir, "_download")
        val archive = File(work, "spleeter.tar.bz2")
        stage("מוריד מודלי הפרדת קול")
        fetch(s.getString("archive_url"), archive, s.optString("archive_sha256", ""), cancel, progress)
        stage("מפרק את מודלי הפרדת הקול")
        val unpacked = File(work, "x")
        unpacked.deleteRecursively()
        unpacked.mkdirs()
        // tar.exe ships with Windows 10+ (bsdtar, reads .tar.bz2)
        val p = ProcessBuilder("tar", "-xjf", archive.absolutePath, "-C", unpacked.absolutePath).redirectErrorStream(true).start()
        val log = p.inputStream.readBytes().toString(Charsets.UTF_8)
        if (p.waitFor() != 0) throw IOException("פירוק הארכיון נכשל: " + log.trim().take(300))
        val inner = File(unpacked, s.optString("archive_inner_dir", ""))
        for (name in hashes.keys()) {
            if (cancel()) throw DownloadCancelled()
            val src = File(inner, name)
            if (!src.isFile) throw IOException("$name חסר בארכיון")
            check(src, hashes.getString(name))
            val part = File(dir, "$name.part")
            src.copyTo(part, true)
            val out = File(dir, name)
            out.delete()
            if (!part.renameTo(out)) throw IOException("שמירת $name נכשלה")
        }
        work.deleteRecursively()
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun check(f: File, expected: String) {
        if (expected.isBlank()) { println("sha256 ${f.name} = ${sha256(f)} (not pinned in models.json)"); return }
        val got = sha256(f)
        if (!got.equals(expected, ignoreCase = true)) { f.delete(); throw IOException("סכום הביקורת של ${f.name} לא תואם - ההורדה נפגמה, נסו שוב") }
    }

    /** Download [url] to [target] through target.part, resuming and retrying. */
    private fun fetch(url: String, target: File, sha: String, cancel: () -> Boolean, progress: (Long, Long) -> Unit) {
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        var lastErr: Exception? = null
        for (attempt in 1..4) {
            try {
                if (cancel()) throw DownloadCancelled()
                val have = if (part.isFile) part.length() else 0L
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 20000
                c.readTimeout = 30000
                c.instanceFollowRedirects = true
                c.setRequestProperty("User-Agent", "ChordSheet-Windows")
                if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
                val code = c.responseCode
                if (code == 416) { part.delete(); continue }                 // stale .part: start again
                if (code !in 200..299) throw IOException("HTTP $code")
                val resumed = code == 206 && have > 0
                val total = if (c.contentLengthLong >= 0) c.contentLengthLong + (if (resumed) have else 0L) else -1L
                var done = if (resumed) have else 0L
                c.inputStream.use { input ->
                    java.io.FileOutputStream(part, resumed).use { sink ->
                        val buf = ByteArray(1 shl 16)
                        var last = 0L
                        while (true) {
                            if (cancel()) throw DownloadCancelled()
                            val n = input.read(buf)
                            if (n < 0) break
                            sink.write(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            if (now - last > 250) { last = now; progress(done, total) }
                        }
                    }
                }
                progress(done, total)
                if (total >= 0 && done != total) throw IOException("ההורדה נקטעה")
                if (part.length() == 0L) throw IOException("הקובץ ריק")
                check(part, sha)
                target.delete()
                if (!part.renameTo(target)) throw IOException("שמירת ${target.name} נכשלה")
                return
            } catch (e: DownloadCancelled) {
                throw e
            } catch (e: Exception) {
                lastErr = e
                if (attempt < 4) try { Thread.sleep(1500L * attempt) } catch (i: InterruptedException) { throw DownloadCancelled() }
            }
        }
        throw IOException("ההורדה נכשלה (" + (lastErr?.message ?: "שגיאה") + ")")
    }
}
