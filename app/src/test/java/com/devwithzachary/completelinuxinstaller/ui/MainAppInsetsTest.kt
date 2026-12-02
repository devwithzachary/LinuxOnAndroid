package com.devwithzachary.completelinuxinstaller.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainAppInsetsTest {

    @Test
    fun `floating IME in PC mode does not count as docked IME`() {
        assertFalse(isDockedImeActive(imeBottomPx = 0, systemBottomPx = 140))
    }

    @Test
    fun `IME accessory bar smaller than taskbar does not override taskbar padding`() {
        assertFalse(isDockedImeActive(imeBottomPx = 100, systemBottomPx = 140))
    }

    @Test
    fun `normal docked soft keyboard is detected as docked IME`() {
        assertTrue(isDockedImeActive(imeBottomPx = 800, systemBottomPx = 120))
    }

    @Test
    fun `docked soft keyboard with zero system bottom insets is detected`() {
        assertTrue(isDockedImeActive(imeBottomPx = 600, systemBottomPx = 0))
    }
}
