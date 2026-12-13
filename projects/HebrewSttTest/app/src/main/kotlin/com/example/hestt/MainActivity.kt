package com.example.hestt

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Debug
import android.os.Environment
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.k2fsa.sherpa.onnx.WaveReader
import java.io.File
import java.io.FileOutputStream

/**
 * אפליקציית בדיקה: האם מודל התמלול העברי רץ על המכשיר, כמה מהר וכמה זיכרון הוא צורך.
 *
 * מקור המודל (לפי הסדר):
 *   1. /sdcard/sherpa-he/  (tokens.txt + encoder/decoder/joiner .int8.onnx)
 *   2. assets/model/       (אם ה-APK נבנה עם המודל בפנים; מועתק פעם אחת ל-filesDir)
 *
 * בדיקת קובץ: שמים /sdcard/test.wav (מונו, PCM 16-bit, עדיף 16kHz).
 * היומן נכתב גם ל-/sdcard/hestt-log.txt כדי שיהיה קל להעתיק.
 */
class MainActivity : Activity() {

    private val sampleRate = 16000

    private lateinit var logView: TextView
    private lateinit var scroll: ScrollView
    private lateinit var btnLoad: Button
    private lateinit var btnWav: Button
    private lateinit var btnMic: Button
    private lateinit var btnThreads: Button

    @Volatile private var recognizer: OnlineRecognizer? = null
    @Volatile private var recording = false
    @Volatile private var busy = false
    private var threads = 1
    private var recordThread: Thread? = null

    // ---------------------------------------------------------------- UI

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }

        btnLoad = makeButton("1. טען מודל") { loadModel() }
        btnWav = makeButton("2. בדיקת test.wav") { runWavBenchmark() }
        btnMic = makeButton("3. הקלטה חיה (התחל)") { toggleMic() }
        btnThreads = makeButton("threads: 1") { cycleThreads() }
        root.addView(btnLoad)
        root.addView(btnWav)
        root.addView(btnMic)
        root.addView(btnThreads)

        logView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        scroll = ScrollView(this)
        scroll.addView(logView)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        setContentView(root)

        log("Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
        log("מכשיר: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        log("ABI: ${android.os.Build.CPU_ABI}")
        log("מעבדים: ${Runtime.getRuntime().availableProcessors()}")
        logMem("התחלה")
    }

    override fun onDestroy() {
        recording = false
        recordThread?.join(1000)
        recognizer?.release()
        recognizer = null
        super.onDestroy()
    }

    private fun makeButton(text: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text
            setOnClickListener { onClick() }
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
        ).toInt()

    private fun log(msg: String) {
        runOnUiThread {
            logView.append(msg + "\n")
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
        try {
            val f = File(Environment.getExternalStorageDirectory(), "hestt-log.txt")
            FileOutputStream(f, true).use { it.write((msg + "\n").toByteArray()) }
        } catch (_: Throwable) {
        }
    }

    private fun setButtons(enabled: Boolean) {
        runOnUiThread {
            btnLoad.isEnabled = enabled
            btnWav.isEnabled = enabled
            btnThreads.isEnabled = enabled
        }
    }

    // ---------------------------------------------------------------- memory

    private fun logMem(tag: String) {
        val mi = Debug.MemoryInfo()
        Debug.getMemoryInfo(mi)
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val sys = ActivityManager.MemoryInfo()
        am.getMemoryInfo(sys)
        log(
            "[זיכרון/$tag] PSS כולל=${mi.totalPss / 1024}MB " +
                "נייטיב=${mi.nativePss / 1024}MB " +
                "פנוי במערכת=${sys.availMem / (1024 * 1024)}MB"
        )
    }

    // ---------------------------------------------------------------- model

    private fun cycleThreads() {
        if (recording || busy) return
        threads = if (threads >= 2) 1 else threads + 1
        btnThreads.text = "threads: $threads"
        recognizer?.release()
        recognizer = null
        log("threads=$threads (צריך לטעון מודל מחדש)")
    }

    private fun loadModel() {
        if (busy || recording) return
        busy = true
        setButtons(false)
        Thread {
            try {
                recognizer?.release()
                recognizer = null
                System.gc()
                logMem("לפני טעינה")

                val dir = prepareModelDir()
                if (dir == null) {
                    log("לא נמצא מודל. שים את הקבצים ב-/sdcard/sherpa-he/ או בנה APK עם המודל.")
                    return@Thread
                }
                log("מודל: ${dir.absolutePath}")

                val config = OnlineRecognizerConfig(
                    featConfig = FeatureConfig(sampleRate = sampleRate, featureDim = 80),
                    modelConfig = OnlineModelConfig(
                        transducer = OnlineTransducerModelConfig(
                            encoder = File(dir, "encoder.int8.onnx").absolutePath,
                            decoder = File(dir, "decoder.int8.onnx").absolutePath,
                            joiner = File(dir, "joiner.int8.onnx").absolutePath,
                        ),
                        tokens = File(dir, "tokens.txt").absolutePath,
                        numThreads = threads,
                        debug = false,
                        provider = "cpu",
                        modelType = "zipformer2",
                    ),
                    endpointConfig = EndpointConfig(
                        rule1 = EndpointRule(false, 2.4f, 0.0f),
                        rule2 = EndpointRule(true, 1.2f, 0.0f),
                        rule3 = EndpointRule(false, 0.0f, 20.0f),
                    ),
                    enableEndpoint = true,
                    decodingMethod = "greedy_search",
                )

                val t0 = SystemClock.elapsedRealtime()
                // newFromFile: assetManager = null
                recognizer = OnlineRecognizer(assetManager = null, config = config)
                val dt = SystemClock.elapsedRealtime() - t0
                log("המודל נטען ב-${dt}ms (threads=$threads)")
                logMem("אחרי טעינה")
            } catch (t: Throwable) {
                log("שגיאה בטעינה: ${t.javaClass.simpleName}: ${t.message}")
            } finally {
                busy = false
                setButtons(true)
            }
        }.start()
    }

    /** מחזיר תיקייה עם 4 הקבצים, או null. */
    private fun prepareModelDir(): File? {
        val required = listOf(
            "tokens.txt", "encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx"
        )
        val ext = File(Environment.getExternalStorageDirectory(), "sherpa-he")
        if (required.all { File(ext, it).exists() }) return ext

        val dst = File(filesDir, "model")
        if (required.all { File(dst, it).exists() }) return dst

        val names = try {
            assets.list("model")?.toList() ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
        if (!required.all { it in names }) return null

        dst.mkdirs()
        log("מעתיק מודל מה-APK (פעם אחת)...")
        for (name in required) {
            assets.open("model/$name").use { input ->
                FileOutputStream(File(dst, name)).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                    }
                }
            }
        }
        return dst
    }

    // ---------------------------------------------------------------- WAV benchmark

    private fun runWavBenchmark() {
        val rec = recognizer
        if (rec == null) {
            log("קודם טען מודל")
            return
        }
        if (busy || recording) return
        busy = true
        setButtons(false)
        Thread {
            try {
                val path = File(Environment.getExternalStorageDirectory(), "test.wav").absolutePath
                if (!File(path).exists()) {
                    log("אין קובץ $path")
                    return@Thread
                }
                val wave = WaveReader.readWave(path)
                val audioSec = wave.samples.size.toDouble() / wave.sampleRate
                log("קובץ: %.1f שניות, %d Hz".format(audioSec, wave.sampleRate))

                val t0 = SystemClock.elapsedRealtime()
                val stream = rec.createStream()
                stream.acceptWaveform(wave.samples, wave.sampleRate)
                // ריפוד שקט כדי שה-chunk האחרון יעובד
                stream.acceptWaveform(FloatArray((1.5f * wave.sampleRate).toInt()), wave.sampleRate)
                stream.inputFinished()
                while (rec.isReady(stream)) {
                    rec.decode(stream)
                }
                val text = rec.getResult(stream).text
                val dt = (SystemClock.elapsedRealtime() - t0) / 1000.0
                stream.release()

                log("תמלול: $text")
                log("זמן עיבוד: %.2fs, RTF=%.2f (מתחת ל-1.0 = בזמן אמת)".format(dt, dt / audioSec))
                logMem("אחרי תמלול")
            } catch (t: Throwable) {
                log("שגיאה: ${t.javaClass.simpleName}: ${t.message}")
            } finally {
                busy = false
                setButtons(true)
            }
        }.start()
    }

    // ---------------------------------------------------------------- live mic

    private fun toggleMic() {
        if (recording) {
            recording = false
            return
        }
        val rec = recognizer
        if (rec == null) {
            log("קודם טען מודל")
            return
        }
        if (busy) return
        recording = true
        btnMic.text = "3. הקלטה חיה (עצור)"
        setButtons(false)

        recordThread = Thread {
            var audio: AudioRecord? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                val chunk = sampleRate / 10 // 100ms
                audio = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf, chunk * 2 * 4)
                )
                if (audio.state != AudioRecord.STATE_INITIALIZED) {
                    log("AudioRecord לא אותחל (הרשאת מיקרופון?)")
                    return@Thread
                }

                val stream = rec.createStream()
                val shorts = ShortArray(chunk)
                val floats = FloatArray(chunk)
                val committed = StringBuilder()
                var lastText = ""
                var audioMs = 0L
                var procMs = 0L
                var worstMs = 0L
                var lastReport = SystemClock.elapsedRealtime()

                audio.startRecording()
                log("מקליט... דבר בעברית")

                while (recording) {
                    val n = audio.read(shorts, 0, chunk)
                    if (n <= 0) continue
                    for (i in 0 until n) floats[i] = shorts[i] / 32768.0f

                    val t0 = SystemClock.elapsedRealtime()
                    stream.acceptWaveform(
                        if (n == chunk) floats else floats.copyOf(n), sampleRate
                    )
                    while (rec.isReady(stream)) {
                        rec.decode(stream)
                    }
                    val text = rec.getResult(stream).text
                    val spent = SystemClock.elapsedRealtime() - t0
                    procMs += spent
                    if (spent > worstMs) worstMs = spent
                    audioMs += n * 1000L / sampleRate

                    if (text != lastText) {
                        lastText = text
                        val shown = committed.toString() + text
                        runOnUiThread { setLiveText(shown) }
                    }
                    if (rec.isEndpoint(stream)) {
                        if (text.isNotEmpty()) committed.append(text).append(' ')
                        rec.reset(stream)
                        lastText = ""
                    }

                    val now = SystemClock.elapsedRealtime()
                    if (now - lastReport > 10_000) {
                        lastReport = now
                        log(
                            "[חי] RTF=%.2f, הכי איטי: %dms".format(
                                procMs.toDouble() / audioMs, worstMs
                            )
                        )
                        logMem("חי")
                    }
                }

                audio.stop()
                val finalText = committed.toString() + rec.getResult(stream).text
                log("תמלול סופי: $finalText")
                if (audioMs > 0) {
                    log("סיכום: RTF=%.2f על %.1f שניות".format(procMs.toDouble() / audioMs, audioMs / 1000.0))
                }
                stream.release()
            } catch (t: Throwable) {
                log("שגיאה: ${t.javaClass.simpleName}: ${t.message}")
            } finally {
                try {
                    audio?.release()
                } catch (_: Throwable) {
                }
                recording = false
                runOnUiThread { btnMic.text = "3. הקלטה חיה (התחל)" }
                setButtons(true)
            }
        }
        recordThread!!.start()
    }

    private var liveLineStart = -1

    /** מציג את הטקסט החי בשורה אחת שמתעדכנת במקום להציף את היומן. */
    private fun setLiveText(text: String) {
        val full = logView.text.toString()
        if (liveLineStart < 0 || liveLineStart > full.length) {
            liveLineStart = full.length
        }
        val base = full.substring(0, liveLineStart)
        logView.text = base + "» " + text
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }
}
