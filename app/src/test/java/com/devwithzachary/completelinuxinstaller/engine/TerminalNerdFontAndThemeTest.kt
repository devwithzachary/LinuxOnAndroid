package com.devwithzachary.completelinuxinstaller.engine

import androidx.compose.ui.graphics.Color
import com.devwithzachary.completelinuxinstaller.theme.TerminalTheme
import com.devwithzachary.completelinuxinstaller.ui.screens.terminal.TerminalFonts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalNerdFontAndThemeTest {

    @Test
    fun nerdFontCodePointDetectionCoversPowerlinePuaAndV3Icons() {
        assertTrue(TerminalFonts.isNerdFontCodePoint(0xE0B0)) // Powerline triangle
        assertTrue(TerminalFonts.isNerdFontCodePoint(0xF17C)) // Font Awesome Linux penguin
        assertTrue(TerminalFonts.isNerdFontCodePoint(0xF033D)) // Nerd Fonts v3 Material Design icon
        assertTrue(TerminalFonts.isNerdFontCodePoint(0x23FB)) // IEC power symbol

        assertFalse(TerminalFonts.isNerdFontCodePoint('A'.code))
        assertFalse(TerminalFonts.isNerdFontCodePoint(' '.code))
        assertFalse(TerminalFonts.isNerdFontCodePoint('~'.code))
    }

    @Test
    fun emulatorStoresBmpAndSupplementaryNerdFontGlyphsAcrossSplitUtf8Chunks() {
        val emulator = TerminalEmulator(cols = 40, rows = 5)
        val folderIcon = String(Character.toChars(0xF024B)) // 4-byte UTF-8 Nerd Font v3 icon
        val line = "\uE0B0 \uF17C $folderIcon code\r\n"
        val bytes = line.toByteArray(Charsets.UTF_8)

        // Split right in the middle of multi-byte UTF-8 sequences
        val split1 = 1
        val split2 = 8
        emulator.appendBytes(bytes.sliceArray(0 until split1), split1)
        emulator.appendBytes(bytes.sliceArray(split1 until split2), split2 - split1)
        emulator.appendBytes(bytes.sliceArray(split2 until bytes.size), bytes.size - split2)

        val row = emulator.getRenderRow(0)
        assertEquals(0xE0B0, row[0].codePoint)
        assertEquals(0xF17C, row[2].codePoint)
        assertEquals(0xF024B, row[4].codePoint)
        assertEquals(folderIcon, row[4].displayText())
        assertEquals('c'.code, row[6].codePoint)

        // Selection copy preserves supplementary code points
        val copied = emulator.getSelectedText(0, 0, 0, 9)
        assertEquals("\uE0B0 \uF17C $folderIcon code", copied)

        // Search maps match column indices accurately even with supplementary code points
        val matches = emulator.searchBuffer("code")
        assertEquals(1, matches.size)
        assertEquals(6, matches[0].startCol)
        assertEquals(9, matches[0].endCol)
    }

    @Test
    fun applyThemeRemapsExistingDefaultAndAnsiCellsWhilePreservingTruecolor() {
        val emulator = TerminalEmulator(cols = 30, rows = 5)
        emulator.applyTheme(TerminalTheme.DRACULA)

        val trueColor = "\u001B[38;2;12;34;56mTC\u001B[0m"
        val greenText = "\u001B[32mOK\u001B[0m"
        val payload = "hi $greenText $trueColor".toByteArray(Charsets.UTF_8)
        emulator.appendBytes(payload, payload.size)

        // Switch to a light theme
        emulator.applyTheme(TerminalTheme.CATPPUCCIN_LATTE)

        val row = emulator.getRenderRow(0)
        // Default foreground remapped from Dracula fg to Catppuccin Latte fg
        assertEquals(TerminalTheme.CATPPUCCIN_LATTE.defaultFg, row[0].fgColor)
        // ANSI green (index 2) remapped from Dracula green to Catppuccin Latte green
        assertEquals(TerminalTheme.CATPPUCCIN_LATTE.ansiColors[2], row[3].fgColor)
        // Truecolor cell preserved unchanged
        assertEquals(Color(12, 34, 56), row[6].fgColor)
    }
}
