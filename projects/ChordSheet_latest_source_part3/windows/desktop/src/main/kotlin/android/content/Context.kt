package android.content

import android.net.Uri
import android.provider.OpenableColumns
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.util.Properties

/**
 * Desktop stand-in for the few android.content.Context features the original (Android-free) sources use:
 * filesDir / cacheDir, assets (= classpath resources), a ContentResolver over plain file URIs and SharedPreferences (a .properties file).
 */
open class Context(val filesDir: File, val cacheDir: File) {
    companion object {
        const val MODE_PRIVATE = 0
    }

    init {
        filesDir.mkdirs()
        cacheDir.mkdirs()
    }

    val applicationContext: Context get() = this

    val assets = AssetManager()
    val contentResolver = ContentResolver()

    private val prefs = HashMap<String, SharedPreferences>()

    @Synchronized
    fun getSharedPreferences(name: String, @Suppress("UNUSED_PARAMETER") mode: Int): SharedPreferences =
        prefs.getOrPut(name) { SharedPreferences(File(filesDir, "$name.properties")) }
}

class AssetManager {
    /** Reads a classpath resource (btc_majmin.bin, and model/ or sep/ files if ever bundled). Throws IOException when missing, like Android. */
    fun open(path: String): InputStream =
        AssetManager::class.java.classLoader.getResourceAsStream(path) ?: throw FileNotFoundException(path)
}

class AssetFileDescriptor(val length: Long) : Closeable {
    override fun close() {}
}

class Cursor(private val value: String?) : Closeable {
    fun moveToFirst() = value != null
    fun getString(@Suppress("UNUSED_PARAMETER") i: Int): String? = value
    override fun close() {}
}

class ContentResolver {
    fun openInputStream(uri: Uri): InputStream? = uri.toFile()?.let { FileInputStream(it) }

    fun openAssetFileDescriptor(uri: Uri, @Suppress("UNUSED_PARAMETER") mode: String): AssetFileDescriptor? =
        uri.toFile()?.takeIf { it.isFile }?.let { AssetFileDescriptor(it.length()) }

    @Suppress("UNUSED_PARAMETER")
    fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): Cursor? {
        val f = uri.toFile() ?: return null
        return Cursor(if (projection?.contains(OpenableColumns.DISPLAY_NAME) == true) f.name else null)
    }
}

class SharedPreferences(private val file: File) {
    private val props = Properties()

    init {
        try { if (file.isFile) FileInputStream(file).use { props.load(it.reader(Charsets.UTF_8)) } } catch (e: Exception) { /* start empty */ }
    }

    @Synchronized fun getBoolean(key: String, def: Boolean) = props.getProperty(key)?.toBooleanStrictOrNull() ?: def
    @Synchronized fun getInt(key: String, def: Int) = props.getProperty(key)?.toIntOrNull() ?: def

    fun edit() = Editor()

    inner class Editor {
        private val changes = LinkedHashMap<String, String?>()
        private var clear = false
        fun putBoolean(key: String, v: Boolean) = also { changes[key] = v.toString() }
        fun putInt(key: String, v: Int) = also { changes[key] = v.toString() }
        fun clear() = also { clear = true }
        fun apply() {
            synchronized(this@SharedPreferences) {
                if (clear) props.clear()
                for ((k, v) in changes) if (v == null) props.remove(k) else props.setProperty(k, v)
                try {
                    file.parentFile?.mkdirs()
                    val tmp = File(file.path + ".tmp")
                    tmp.outputStream().use { props.store(it.writer(Charsets.UTF_8), null) }
                    file.delete()
                    tmp.renameTo(file)
                } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }
}
