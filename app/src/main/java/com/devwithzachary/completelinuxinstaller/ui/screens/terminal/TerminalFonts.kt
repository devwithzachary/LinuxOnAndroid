package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.devwithzachary.completelinuxinstaller.R
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

object TerminalFonts {
    const val JETBRAINS_MONO = "JetBrains Mono"
    const val UBUNTU_MONO = "Ubuntu Mono"
    const val MONOSPACE = "Monospace"
    const val CURSIVE = "Cursive"
    const val CASUAL = "Casual"
    const val SERIF = "Serif"
    const val SANS_SERIF = "Sans Serif"
    const val CYBER_GLYPHS = "CyberGlyphs"

    const val CUSTOM_FONT_PREFIX = "custom_font:"
    private const val CUSTOM_FONTS_DIR = "custom_fonts"
    private const val MAX_CUSTOM_FONT_BYTES = 25 * 1024 * 1024

    const val DEFAULT_FONT = JETBRAINS_MONO

    data class CustomFontEntry(
        val id: String,
        val displayName: String,
        val fileName: String
    )

    val AVAILABLE_FONTS = listOf(
        JETBRAINS_MONO,
        UBUNTU_MONO,
        MONOSPACE,
        CURSIVE,
        CASUAL,
        SERIF,
        SANS_SERIF,
        CYBER_GLYPHS
    )

    val JetBrainsMonoFontFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
            Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
        )
    }

    val UbuntuMonoFontFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.ubuntu_mono_regular, FontWeight.Normal),
            Font(R.font.ubuntu_mono_bold, FontWeight.Bold)
        )
    }

    val NerdSymbolsFontFamily: FontFamily by lazy {
        FontFamily(
            Font(R.font.symbols_nerd_font_mono, FontWeight.Normal)
        )
    }

    val CursiveFontFamily: FontFamily by lazy {
        FontFamily.Cursive
    }

    val CasualFontFamily: FontFamily by lazy {
        try {
            FontFamily(Typeface.create("casual", Typeface.NORMAL))
        } catch (_: Throwable) {
            FontFamily.Cursive
        }
    }

    val SerifFontFamily: FontFamily by lazy {
        FontFamily.Serif
    }

    val SansSerifFontFamily: FontFamily by lazy {
        FontFamily.SansSerif
    }

    /**
     * Cache typefaces to avoid repeatedly parsing font resources on every render frame.
     */
    private val typefaceCache = mutableMapOf<String, Typeface>()
    private var nerdSymbolsTypeface: Typeface? = null

    fun getNerdSymbolsTypeface(context: Context): Typeface? {
        nerdSymbolsTypeface?.let { return it }
        return try {
            ResourcesCompat.getFont(context, R.font.symbols_nerd_font_mono)?.also {
                nerdSymbolsTypeface = it
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun isNerdFontCodePoint(codePoint: Int): Boolean {
        return codePoint in 0xE000..0xF8FF ||
            codePoint in 0xF0000..0xFFFFD ||
            codePoint in 0x23FB..0x23FE ||
            codePoint == 0x2B58 ||
            codePoint == 0x2665 ||
            codePoint == 0x26A1
    }

    fun isCustomFont(fontName: String?): Boolean {
        return !fontName.isNullOrBlank() && fontName.startsWith(CUSTOM_FONT_PREFIX) &&
            fontName.length > CUSTOM_FONT_PREFIX.length
    }

    fun getDisplayName(fontName: String): String {
        if (!isCustomFont(fontName)) return fontName
        val fileName = fontName.removePrefix(CUSTOM_FONT_PREFIX)
        return formatCustomDisplayName(fileName)
    }

    private fun formatCustomDisplayName(fileName: String): String {
        return fileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifEmpty { "Custom Font" }
    }

    private fun customFontsDir(context: Context): File {
        return File(context.filesDir, CUSTOM_FONTS_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    fun listCustomFonts(context: Context): List<CustomFontEntry> {
        val dir = customFontsDir(context)
        val files = dir.listFiles() ?: return emptyList()
        return files
            .filter { it.isFile && (it.name.endsWith(".ttf", ignoreCase = true) || it.name.endsWith(".otf", ignoreCase = true) || it.name.endsWith(".ttc", ignoreCase = true)) }
            .sortedBy { it.name.lowercase() }
            .map { file ->
                CustomFontEntry(
                    id = "$CUSTOM_FONT_PREFIX${file.name}",
                    displayName = formatCustomDisplayName(file.name),
                    fileName = file.name
                )
            }
    }

    fun importCustomFont(
        context: Context,
        rawFileName: String,
        inputStream: InputStream
    ): Result<CustomFontEntry> {
        val safeBase = rawFileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifEmpty { "custom_font.ttf" }
        val ext = safeBase.substringAfterLast('.', "").lowercase()
        val normalizedFileName = if (ext in setOf("ttf", "otf", "ttc")) safeBase else "$safeBase.ttf"

        val dir = customFontsDir(context)
        val tempFile = File(dir, ".import_${System.currentTimeMillis()}.tmp")

        return try {
            var totalBytes = 0
            val header = ByteArray(4)
            var headerRead = 0
            val buffer = ByteArray(8192)

            FileOutputStream(tempFile).use { out ->
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read < 0) break
                    if (read == 0) continue
                    if (headerRead < 4) {
                        val copyLen = minOf(4 - headerRead, read)
                        System.arraycopy(buffer, 0, header, headerRead, copyLen)
                        headerRead += copyLen
                    }
                    totalBytes += read
                    if (totalBytes > MAX_CUSTOM_FONT_BYTES) {
                        return Result.failure(IllegalArgumentException("Font file exceeds 25 MB limit"))
                    }
                    out.write(buffer, 0, read)
                }
            }

            if (headerRead < 4 || !isSupportedFontHeader(header)) {
                tempFile.delete()
                return Result.failure(IllegalArgumentException("Unsupported font format (select a .ttf or .otf file)"))
            }

            // Validate that Android's font parser can load the file cleanly
            try {
                Typeface.createFromFile(tempFile)
            } catch (t: Throwable) {
                tempFile.delete()
                return Result.failure(IllegalArgumentException("Invalid font file: ${t.message}"))
            }

            val destFile = File(dir, normalizedFileName)
            if (destFile.exists()) {
                destFile.delete()
            }
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            val fontId = "$CUSTOM_FONT_PREFIX${destFile.name}"
            typefaceCache.remove("${fontId}_normal")
            typefaceCache.remove("${fontId}_bold")

            Result.success(
                CustomFontEntry(
                    id = fontId,
                    displayName = formatCustomDisplayName(destFile.name),
                    fileName = destFile.name
                )
            )
        } catch (e: Exception) {
            tempFile.delete()
            Result.failure(e)
        }
    }

    fun deleteCustomFont(context: Context, fontId: String): Boolean {
        if (!isCustomFont(fontId)) return false
        val fileName = fontId.removePrefix(CUSTOM_FONT_PREFIX)
        val file = File(customFontsDir(context), fileName)
        typefaceCache.remove("${fontId}_normal")
        typefaceCache.remove("${fontId}_bold")
        return if (file.exists()) file.delete() else false
    }

    private fun isSupportedFontHeader(header: ByteArray): Boolean {
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        val isSfnt = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
        val tag = String(header, Charsets.US_ASCII)
        return isSfnt || tag == "OTTO" || tag == "true" || tag == "ttcf"
    }

    fun getTypeface(context: Context, fontName: String, bold: Boolean = false): Typeface {
        val cacheKey = "${fontName}_${if (bold) "bold" else "normal"}"
        typefaceCache[cacheKey]?.let { return it }

        val style = if (bold) Typeface.BOLD else Typeface.NORMAL
        val typeface = try {
            when {
                isCustomFont(fontName) -> {
                    val fileName = fontName.removePrefix(CUSTOM_FONT_PREFIX)
                    val fontFile = File(customFontsDir(context), fileName)
                    if (fontFile.exists()) {
                        val base = Typeface.createFromFile(fontFile)
                        if (bold) Typeface.create(base, Typeface.BOLD) else base
                    } else {
                        val resId = if (bold) R.font.jetbrains_mono_bold else R.font.jetbrains_mono_regular
                        ResourcesCompat.getFont(context, resId) ?: Typeface.create(Typeface.MONOSPACE, style)
                    }
                }
                fontName == UBUNTU_MONO -> {
                    val resId = if (bold) R.font.ubuntu_mono_bold else R.font.ubuntu_mono_regular
                    ResourcesCompat.getFont(context, resId) ?: Typeface.create(Typeface.MONOSPACE, style)
                }
                fontName == CURSIVE -> Typeface.create("cursive", style)
                fontName == CASUAL -> Typeface.create("casual", style)
                fontName == SERIF -> Typeface.create(Typeface.SERIF, style)
                fontName == SANS_SERIF -> Typeface.create(Typeface.SANS_SERIF, style)
                fontName == JETBRAINS_MONO || fontName == MONOSPACE || fontName == CYBER_GLYPHS -> {
                    val resId = if (bold) R.font.jetbrains_mono_bold else R.font.jetbrains_mono_regular
                    ResourcesCompat.getFont(context, resId) ?: Typeface.create(Typeface.MONOSPACE, style)
                }
                else -> {
                    val resId = if (bold) R.font.jetbrains_mono_bold else R.font.jetbrains_mono_regular
                    ResourcesCompat.getFont(context, resId) ?: Typeface.create(Typeface.MONOSPACE, style)
                }
            }
        } catch (_: Throwable) {
            Typeface.create(Typeface.MONOSPACE, style)
        }

        typefaceCache[cacheKey] = typeface
        return typeface
    }

    fun getComposeFontFamily(fontName: String): FontFamily {
        return when (fontName) {
            UBUNTU_MONO -> UbuntuMonoFontFamily
            CURSIVE -> CursiveFontFamily
            CASUAL -> CasualFontFamily
            SERIF -> SerifFontFamily
            SANS_SERIF -> SansSerifFontFamily
            JETBRAINS_MONO, MONOSPACE, CYBER_GLYPHS -> JetBrainsMonoFontFamily
            else -> JetBrainsMonoFontFamily
        }
    }

    fun getComposeFontFamily(context: Context, fontName: String): FontFamily {
        if (!isCustomFont(fontName)) {
            return getComposeFontFamily(fontName)
        }
        return try {
            FontFamily(getTypeface(context, fontName, bold = false))
        } catch (_: Throwable) {
            JetBrainsMonoFontFamily
        }
    }

    fun normalizeFontName(fontName: String?): String {
        if (isCustomFont(fontName)) return fontName!!
        return when (fontName) {
            UBUNTU_MONO -> UBUNTU_MONO
            JETBRAINS_MONO -> JETBRAINS_MONO
            MONOSPACE -> MONOSPACE
            CURSIVE -> CURSIVE
            CASUAL -> CASUAL
            SERIF -> SERIF
            SANS_SERIF -> SANS_SERIF
            CYBER_GLYPHS -> CYBER_GLYPHS
            else -> DEFAULT_FONT
        }
    }

    fun isMonospace(fontName: String?): Boolean {
        return when (fontName) {
            CURSIVE, CASUAL, SERIF, SANS_SERIF -> false
            UBUNTU_MONO, MONOSPACE, CYBER_GLYPHS, JETBRAINS_MONO -> true
            else -> true
        }
    }
}
