package com.devwithzachary.completelinuxinstaller.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalThemeCodecTest {

    @Test
    fun allPresetsHaveUniqueIdsAnd16AnsiColors() {
        val ids = TerminalTheme.PRESETS.map { it.id }
        assertEquals(16, TerminalTheme.PRESETS.size)
        assertEquals(ids.size, ids.toSet().size)
        for (preset in TerminalTheme.PRESETS) {
            assertEquals("Expected 16 ANSI colors for ${preset.id}", 16, preset.ansiColors.size)
        }
    }

    @Test
    fun jsonExportAndImportRoundTripPreservesPalette() {
        val source = TerminalTheme.CATPPUCCIN_MOCHA.copy(name = "My Mocha", isCustom = true)
        val json = TerminalThemeCodec.exportToJson(source)
        val imported = TerminalThemeCodec.importTheme(json).getOrThrow()

        assertTrue(imported.isCustom)
        assertTrue(imported.id.startsWith("custom_"))
        assertEquals("My Mocha", imported.name)
        assertEquals(source.defaultFg, imported.defaultFg)
        assertEquals(source.defaultBg, imported.defaultBg)
        assertEquals(source.cursorColor, imported.cursorColor)
        assertEquals(source.selectionColor, imported.selectionColor)
        assertEquals(source.ansiColors, imported.ansiColors)
    }

    @Test
    fun windowsTerminalJsonImportWorks() {
        val wtJson = """
            {
              "name": "Tokyo Night WT",
              "foreground": "#C0CAF5",
              "background": "#1A1B26",
              "cursorColor": "#C0CAF5",
              "selectionBackground": "#33467C",
              "black": "#15161E",
              "red": "#F7768E",
              "green": "#9ECE6A",
              "yellow": "#E0AF68",
              "blue": "#7AA2F7",
              "purple": "#BB9AF7",
              "cyan": "#7DCFFF",
              "white": "#A9B1D6",
              "brightBlack": "#414868",
              "brightRed": "#F7768E",
              "brightGreen": "#9ECE6A",
              "brightYellow": "#E0AF68",
              "brightBlue": "#7AA2F7",
              "brightPurple": "#BB9AF7",
              "brightCyan": "#7DCFFF",
              "brightWhite": "#C0CAF5"
            }
        """.trimIndent()

        val imported = TerminalThemeCodec.importTheme(wtJson).getOrThrow()
        assertEquals("Tokyo Night WT", imported.name)
        assertEquals(Color(0xFFC0CAF5), imported.defaultFg)
        assertEquals(Color(0xFF1A1B26), imported.defaultBg)
        assertEquals(Color(0xFF33467C), imported.selectionColor)
        assertEquals(Color(0xFFF7768E), imported.ansiColors[1])
        assertEquals(Color(0xFFBB9AF7), imported.ansiColors[13])
    }

    @Test
    fun termuxPropertiesExportAndImportRoundTrip() {
        val source = TerminalTheme.NORD
        val props = TerminalThemeCodec.exportToProperties(source)
        val imported = TerminalThemeCodec.importTheme(props).getOrThrow()

        assertEquals("Nord", imported.name)
        assertEquals(source.defaultFg, imported.defaultFg)
        assertEquals(source.defaultBg, imported.defaultBg)
        assertEquals(source.cursorColor, imported.cursorColor)
        assertEquals(source.selectionColor, imported.selectionColor)
        assertEquals(source.ansiColors, imported.ansiColors)
    }

    @Test
    fun listSerializationRoundTrip() {
        val themes = listOf(
            TerminalTheme.DRACULA.copy(id = "custom_1", name = "Custom One", isCustom = true),
            TerminalTheme.GRUVBOX_LIGHT.copy(id = "custom_2", name = "Custom Two", isCustom = true)
        )
        val serialized = TerminalThemeCodec.serializeList(themes)
        val restored = TerminalThemeCodec.deserializeList(serialized)

        assertEquals(2, restored.size)
        assertEquals("custom_1", restored[0].id)
        assertEquals("Custom One", restored[0].name)
        assertEquals(themes[0].ansiColors, restored[0].ansiColors)
        assertEquals("custom_2", restored[1].id)
        assertEquals(themes[1].defaultBg, restored[1].defaultBg)
    }

    @Test
    fun malformedInputReturnsFailure() {
        assertTrue(TerminalThemeCodec.importTheme("").isFailure)
        assertTrue(TerminalThemeCodec.importTheme("{not valid json").isFailure)
        assertTrue(TerminalThemeCodec.importTheme("""{"name":"Missing Colors"}""").isFailure)
        assertTrue(TerminalThemeCodec.importTheme("color0=#111111").isFailure)
    }
}
