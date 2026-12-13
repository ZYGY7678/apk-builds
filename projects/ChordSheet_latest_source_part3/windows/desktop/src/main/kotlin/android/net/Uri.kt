package android.net

import java.io.File

/** Desktop Uri: only file paths / file: URIs (what the original code needs to identify and open a song). */
class Uri private constructor(private val text: String, private val file: File?) {
    override fun toString() = text
    fun toFile(): File? = file
    val path: String? get() = file?.path

    override fun equals(other: Any?) = other is Uri && other.text == text
    override fun hashCode() = text.hashCode()

    companion object {
        fun fromFile(f: File) = Uri(f.absoluteFile.toURI().toString(), f.absoluteFile)
        fun parse(s: String): Uri =
            if (s.startsWith("file:")) fromFile(File(java.net.URI(s))) else fromFile(File(s))
    }
}
