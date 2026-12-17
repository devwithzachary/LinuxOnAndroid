package com.devwithzachary.completelinuxinstaller.theme

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Serialization, export, and multi-format import helpers for [TerminalTheme].
 *
 * Supports:
 * 1. LinuxOnAndroid JSON (`name`, `foreground`, `background`, `cursor`, `selection`, `ansi` array)
 * 2. Windows Terminal JSON (`name`, `foreground`, `background`, `cursorColor`, `selectionBackground`,
 *    `black`, `red`, `green`, `yellow`, `blue`, `purple`, `cyan`, `white`, `bright*`)
 * 3. Termux `colors.properties` (`foreground`, `background`, `cursor`, `selection`, `color0`..`color15`)
 */
object TerminalThemeCodec {

    private val WINDOWS_TERMINAL_ANSI_KEYS = listOf(
        "black", "red", "green", "yellow",
        "blue", "purple", "cyan", "white",
        "brightBlack", "brightRed", "brightGreen", "brightYellow",
        "brightBlue", "brightPurple", "brightCyan", "brightWhite"
    )

    fun serializeList(themes: List<TerminalTheme>): String {
        val arr = JSONArray()
        for (theme in themes) {
            arr.put(toJsonObject(theme, includeId = true))
        }
        return arr.toString()
    }

    fun deserializeList(raw: String): List<TerminalTheme> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<TerminalTheme>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                parseLinuxOnAndroidJson(obj, fallbackName = "Custom ${i + 1}", preserveId = true)
                    .getOrNull()
                    ?.let { result.add(it) }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun exportToJson(theme: TerminalTheme): String {
        return toJsonObject(theme, includeId = false).toString(2)
    }

    fun exportToProperties(theme: TerminalTheme): String {
        val sb = StringBuilder()
        sb.append("# Theme: ").append(theme.name).append('\n')
        sb.append("foreground=").append(TerminalTheme.colorToRgbHex(theme.defaultFg)).append('\n')
        sb.append("background=").append(TerminalTheme.colorToRgbHex(theme.defaultBg)).append('\n')
        sb.append("cursor=").append(TerminalTheme.colorToRgbHex(theme.cursorColor)).append('\n')
        sb.append("selection=").append(TerminalTheme.colorToRgbHex(theme.selectionColor)).append('\n')
        for (i in 0 until 16) {
            val c = theme.ansiColors.getOrElse(i) { TerminalTheme.DEFAULT.ansiColors[i] }
            sb.append("color").append(i).append('=').append(TerminalTheme.colorToRgbHex(c)).append('\n')
        }
        return sb.toString().trimEnd()
    }

    fun importTheme(rawText: String, fallbackName: String = "Imported Theme"): Result<TerminalTheme> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Theme input is empty"))
        }

        if (trimmed.startsWith("{")) {
            val obj = try {
                JSONObject(trimmed)
            } catch (e: Exception) {
                return Result.failure(IllegalArgumentException("Invalid JSON: ${e.message}"))
            }
            return if (obj.has("ansi")) {
                parseLinuxOnAndroidJson(obj, fallbackName = fallbackName, preserveId = false)
            } else {
                parseWindowsTerminalJson(obj, fallbackName = fallbackName)
            }
        }

        return parseProperties(trimmed, fallbackName = fallbackName)
    }

    private fun toJsonObject(theme: TerminalTheme, includeId: Boolean): JSONObject {
        val obj = JSONObject()
        if (includeId) {
            obj.put("id", theme.id)
        }
        obj.put("name", theme.name)
        obj.put("foreground", TerminalTheme.colorToRgbHex(theme.defaultFg))
        obj.put("background", TerminalTheme.colorToRgbHex(theme.defaultBg))
        obj.put("cursor", TerminalTheme.colorToRgbHex(theme.cursorColor))
        obj.put("selection", TerminalTheme.colorToRgbHex(theme.selectionColor))
        val ansi = JSONArray()
        for (i in 0 until 16) {
            val c = theme.ansiColors.getOrElse(i) { TerminalTheme.DEFAULT.ansiColors[i] }
            ansi.put(TerminalTheme.colorToRgbHex(c))
        }
        obj.put("ansi", ansi)
        return obj
    }

    private fun parseLinuxOnAndroidJson(
        obj: JSONObject,
        fallbackName: String,
        preserveId: Boolean
    ): Result<TerminalTheme> {
        val fgHex = obj.optString("foreground", "").trim()
        val bgHex = obj.optString("background", "").trim()
        if (!isValidHexColor(fgHex) || !isValidHexColor(bgHex)) {
            return Result.failure(IllegalArgumentException("JSON must include valid 'foreground' and 'background' hex colors"))
        }

        val fg = TerminalTheme.hexToColor(fgHex)
        val bg = TerminalTheme.hexToColor(bgHex)
        val cursorHex = obj.optString("cursor", "").trim()
        val cursor = if (isValidHexColor(cursorHex)) TerminalTheme.hexToColor(cursorHex) else fg
        val selHex = obj.optString("selection", "").trim()
        val selection = if (isValidHexColor(selHex)) TerminalTheme.hexToColor(selHex) else TerminalTheme.DEFAULT.selectionColor

        val ansiArr = obj.optJSONArray("ansi")
        val ansiColors = MutableList(16) { i ->
            val hex = ansiArr?.optString(i, "")?.trim().orEmpty()
            if (isValidHexColor(hex)) TerminalTheme.hexToColor(hex) else TerminalTheme.DEFAULT.ansiColors[i]
        }

        val name = obj.optString("name", "").trim().ifEmpty { fallbackName }
        val id = if (preserveId) {
            obj.optString("id", "").trim().ifEmpty { newCustomId() }
        } else {
            newCustomId()
        }

        return Result.success(
            TerminalTheme(
                id = id,
                name = name,
                defaultFg = fg,
                defaultBg = bg,
                cursorColor = cursor,
                selectionColor = selection,
                ansiColors = ansiColors,
                isCustom = true
            )
        )
    }

    private fun parseWindowsTerminalJson(obj: JSONObject, fallbackName: String): Result<TerminalTheme> {
        val fgHex = obj.optString("foreground", "").trim()
        val bgHex = obj.optString("background", "").trim()
        if (!isValidHexColor(fgHex) || !isValidHexColor(bgHex)) {
            return Result.failure(IllegalArgumentException("Windows Terminal JSON must include valid 'foreground' and 'background' hex colors"))
        }

        val fg = TerminalTheme.hexToColor(fgHex)
        val bg = TerminalTheme.hexToColor(bgHex)
        val cursorHex = obj.optString("cursorColor", obj.optString("cursor", "")).trim()
        val cursor = if (isValidHexColor(cursorHex)) TerminalTheme.hexToColor(cursorHex) else fg
        val selHex = obj.optString("selectionBackground", obj.optString("selection", "")).trim()
        val selection = if (isValidHexColor(selHex)) TerminalTheme.hexToColor(selHex) else TerminalTheme.DEFAULT.selectionColor

        val ansiColors = MutableList(16) { i ->
            val key = WINDOWS_TERMINAL_ANSI_KEYS[i]
            val hex = obj.optString(key, "").trim()
            if (isValidHexColor(hex)) TerminalTheme.hexToColor(hex) else TerminalTheme.DEFAULT.ansiColors[i]
        }

        val name = obj.optString("name", "").trim().ifEmpty { fallbackName }
        return Result.success(
            TerminalTheme(
                id = newCustomId(),
                name = name,
                defaultFg = fg,
                defaultBg = bg,
                cursorColor = cursor,
                selectionColor = selection,
                ansiColors = ansiColors,
                isCustom = true
            )
        )
    }

    private fun parseProperties(rawText: String, fallbackName: String): Result<TerminalTheme> {
        var parsedName: String? = null
        val map = mutableMapOf<String, String>()

        for (rawLine in rawText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#") || line.startsWith("!")) {
                val commentBody = line.drop(1).trim()
                val lower = commentBody.lowercase()
                if (lower.startsWith("theme:") || lower.startsWith("name:")) {
                    val candidate = commentBody.substringAfter(':').trim()
                    if (candidate.isNotEmpty()) parsedName = candidate
                }
                continue
            }

            val sepIdx = line.indexOfFirst { it == '=' || it == ':' }
            if (sepIdx <= 0) continue
            val key = line.substring(0, sepIdx).trim().lowercase()
            val value = line.substring(sepIdx + 1).trim()
            if (value.isNotEmpty()) {
                map[key] = value
            }
        }

        val fgHex = map["foreground"].orEmpty()
        val bgHex = map["background"].orEmpty()
        if (!isValidHexColor(fgHex) || !isValidHexColor(bgHex)) {
            return Result.failure(IllegalArgumentException("Properties theme must include valid 'foreground' and 'background' hex colors"))
        }

        val fg = TerminalTheme.hexToColor(fgHex)
        val bg = TerminalTheme.hexToColor(bgHex)
        val cursorHex = map["cursor"].orEmpty()
        val cursor = if (isValidHexColor(cursorHex)) TerminalTheme.hexToColor(cursorHex) else fg
        val selHex = map["selection"].orEmpty()
        val selection = if (isValidHexColor(selHex)) TerminalTheme.hexToColor(selHex) else TerminalTheme.DEFAULT.selectionColor

        val ansiColors = MutableList(16) { i ->
            val hex = map["color$i"].orEmpty()
            if (isValidHexColor(hex)) TerminalTheme.hexToColor(hex) else TerminalTheme.DEFAULT.ansiColors[i]
        }

        return Result.success(
            TerminalTheme(
                id = newCustomId(),
                name = parsedName ?: fallbackName,
                defaultFg = fg,
                defaultBg = bg,
                cursorColor = cursor,
                selectionColor = selection,
                ansiColors = ansiColors,
                isCustom = true
            )
        )
    }

    private fun isValidHexColor(raw: String): Boolean {
        val clean = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        if (clean.length != 6 && clean.length != 8) return false
        return clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    private fun newCustomId(): String = "custom_${UUID.randomUUID().toString().take(8)}"
}
