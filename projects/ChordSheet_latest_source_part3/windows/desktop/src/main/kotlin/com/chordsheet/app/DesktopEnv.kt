package com.chordsheet.app

import android.content.Context
import java.io.File

/** Where the desktop app keeps its data, and the Context the original sources expect. */
object DesktopEnv {
    /** %APPDATA%\ChordSheet (filesDir: settings, library, models). CHORDSHEET_HOME overrides it (tests). */
    fun homeDir(): File {
        System.getenv("CHORDSHEET_HOME")?.takeIf { it.isNotBlank() }?.let { return File(it) }
        val appData = System.getenv("APPDATA")
        return if (!appData.isNullOrBlank()) File(appData, "ChordSheet") else File(System.getProperty("user.home"), ".chordsheet")
    }

    fun context(home: File = homeDir()): Context = Context(home, File(home, "cache"))

    /** ffmpeg.exe: CHORDSHEET_FFMPEG, else <app>\ffmpeg\ffmpeg.exe next to the jars, else the PATH. */
    fun ffmpeg(): String {
        System.getenv("CHORDSHEET_FFMPEG")?.takeIf { File(it).isFile }?.let { return it }
        val lib = try { File(DesktopEnv::class.java.protectionDomain.codeSource.location.toURI()).parentFile } catch (e: Exception) { null }
        for (base in listOfNotNull(lib?.parentFile, lib, File("."))) {
            val f = File(base, "ffmpeg" + File.separator + "ffmpeg.exe")
            if (f.isFile) return f.absolutePath
        }
        return "ffmpeg"
    }
}
