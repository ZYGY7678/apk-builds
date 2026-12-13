// Part 2+3: desktop engine layer + Swing UI (Main.kt, Screens.kt, Song.kt, Modes.kt, Views.kt, Theme.kt, Player.kt). Independent from the Android Gradle project.
// The ORIGINAL Android-free sources are compiled unchanged from ../../app/src/main/java; only
//  - Exporter.kt gets its PDF function (android PdfDocument) swapped for DesktopPdf (the docx part stays as is)
//  - AudioDecoder.kt / Tone.kt (MediaCodec / MediaPlayer) are replaced by desktop versions in src/main/kotlin
//  - the `android.*` classes the originals touch (Context, Uri, SharedPreferences...) come from the small shim in src/main/kotlin/android
plugins {
    kotlin("jvm") version "1.9.24"
    application
}

val origJava = file("../../app/src/main/java")
val origAssets = file("../../app/src/main/assets")
val copied = layout.buildDirectory.dir("orig-src")

// Android-free files, reused as they are
val reused = listOf(
    "il/ozerishi/Native.java",
    "com/chordsheet/app/BtcEngine.java",
    "com/chordsheet/app/ChordDetector.kt",
    "com/chordsheet/app/ChordTools.kt",
    "com/chordsheet/app/SheetBuilder.kt",
    "com/chordsheet/app/LyricsTranscriber.kt",
    "com/chordsheet/app/VocalSeparation.kt",
    "com/chordsheet/app/ModelPack.kt",
    "com/chordsheet/app/Settings.kt",
    "com/chordsheet/app/Library.kt",
)

val syncOriginal = tasks.register<Sync>("syncOriginal") {
    from(origJava) { include(reused) }
    into(copied)
}

val genExporter = tasks.register("genExporter") {
    val src = file("../../app/src/main/java/com/chordsheet/app/Exporter.kt")
    val out = layout.buildDirectory.file("orig-src/com/chordsheet/app/Exporter.kt")
    inputs.file(src)
    outputs.file(out)
    dependsOn(syncOriginal)          // Sync would otherwise delete the generated file
    doLast {
        val t = src.readText()
        val a = t.indexOf("    fun pdf(")
        val b = t.indexOf("    private fun esc")
        if (a < 0 || b < a) throw GradleException("Exporter.kt layout changed: cannot swap the pdf function")
        val patched = (t.substring(0, a) +
            "    fun pdf(lines: List<SheetLine>, out: OutputStream) = DesktopPdf.write(lines, out)\n\n" +
            t.substring(b)).replace("import android.graphics.pdf.PdfDocument\n", "")
        out.get().asFile.parentFile.mkdirs()
        out.get().asFile.writeText(patched)
    }
}

sourceSets {
    main {
        java.srcDir(copied)
        resources.srcDir(origAssets)      // btc_majmin.bin on the classpath (replaces Android assets/)
    }
}

tasks.named("compileKotlin") { dependsOn(syncOriginal, genExporter) }
tasks.named("compileJava") { dependsOn(syncOriginal, genExporter) }
tasks.processResources {
    from("../models.json")   // read by ModelDownloader
    from("../../app/src/main/res/mipmap-xxxhdpi") { include("ic_launcher.png"); rename("ic_launcher.png", "icon.png") }   // window icon
}

dependencies {
    implementation("org.json:json:20240303")          // same org.json API as Android has built in (Library.kt)
    implementation("org.apache.pdfbox:pdfbox:2.0.31") // PDF export
}

application {
    applicationName = "ChordSheet"
    mainClass.set("com.chordsheet.app.MainKt")   // the Swing UI (HeadlessTestKt is still used by the workflow test)
    applicationDefaultJvmArgs = listOf("-Dfile.encoding=UTF-8")
}
