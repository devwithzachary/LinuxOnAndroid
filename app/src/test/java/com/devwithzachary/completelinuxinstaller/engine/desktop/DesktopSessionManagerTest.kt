package com.devwithzachary.completelinuxinstaller.engine.desktop

import org.junit.Assert.*
import org.junit.Test

class DesktopSessionManagerTest {

    @Test
    fun testConstants_ports() {
        assertEquals(5901, DesktopSessionManager.DEFAULT_VNC_PORT)
    }

    @Test
    fun testDesktopTouchMode_labels() {
        assertEquals("Touch Screen", DesktopTouchMode.DIRECT_TOUCH.label)
        assertEquals("Trackpad", DesktopTouchMode.TRACKPAD.label)
    }

    @Test
    fun testDesktopUiState_defaults() {
        val state = DesktopUiState()
        assertEquals(DesktopTouchMode.TRACKPAD, state.touchMode)
        assertEquals("root", state.selectedUser)
        assertEquals(listOf("root"), state.availableUsers)
        assertEquals(DesktopResolution.AUTO, state.resolution)
        assertEquals(100, state.uiScalePercent)
    }

    @Test
    fun testVncKeyMapper_additionalKeys() {
        assertEquals(VncKeyMapper.KEY_DELETE, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_FORWARD_DEL))
        assertEquals(VncKeyMapper.KEY_TAB, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_TAB))
        assertEquals(VncKeyMapper.KEY_RETURN, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_NUMPAD_ENTER))
        assertEquals(VncKeyMapper.KEY_LEFT, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(VncKeyMapper.KEY_RIGHT, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(VncKeyMapper.KEY_PAGE_UP, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_PAGE_UP))
        assertEquals(VncKeyMapper.KEY_PAGE_DOWN, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_PAGE_DOWN))
        assertEquals(VncKeyMapper.KEY_SUPER_LEFT, VncKeyMapper.androidKeyCodeToKeysym(android.view.KeyEvent.KEYCODE_META_LEFT))
    }

    @Test
    fun testDesktopResolution_scalingMath() {
        val baseW = 1080
        val baseH = 2160

        // 100% scale
        val scale100 = 100 / 100f
        val w100 = (((baseW / scale100).toInt() / 2) * 2)
        val h100 = (((baseH / scale100).toInt() / 2) * 2)
        assertEquals(1080, w100)
        assertEquals(2160, h100)

        // 150% scale
        val scale150 = 150 / 100f
        val w150 = (((baseW / scale150).toInt() / 2) * 2)
        val h150 = (((baseH / scale150).toInt() / 2) * 2)
        assertEquals(720, w150)
        assertEquals(1440, h150)
        // Aspect ratio exact match
        assertEquals((baseW.toDouble() / baseH), (w150.toDouble() / h150), 0.001)

        // 200% scale
        val scale200 = 200 / 100f
        val w200 = (((baseW / scale200).toInt() / 2) * 2)
        val h200 = (((baseH / scale200).toInt() / 2) * 2)
        assertEquals(540, w200)
        assertEquals(1080, h200)
        assertEquals((baseW.toDouble() / baseH), (w200.toDouble() / h200), 0.001)
    }

    @Test
    fun testScalePresets() {
        assertEquals(listOf(100, 125, 150, 175, 200), DesktopResolution.SCALE_PRESETS)
    }

    @Test
    fun testDesktopUiState_scaleDefaults() {
        val state = DesktopUiState(uiScalePercent = 150)
        assertEquals(150, state.uiScalePercent)
        assertEquals(DesktopResolution.AUTO, state.resolution)
    }

    @Test
    fun testStandardXstartupAndVncWrapper_trimDaemonsAndAvoidPkillF() {
        val xstartup = DesktopConfigHelper.buildStandardXstartupScript()
        assertTrue(xstartup.contains("# loa-xstartup-v4"))
        assertTrue(xstartup.contains("LOA_DESKTOP_ENV"))
        assertTrue(xstartup.contains("LOA_LAYOUT_PRESET"))
        assertTrue(xstartup.contains("hidpi)"))
        assertTrue(xstartup.contains("_LOA_DPI=144"))
        assertTrue(xstartup.contains("Xft.dpi"))
        assertTrue(xstartup.contains("lxqt)"))
        assertTrue(xstartup.contains("openbox)"))
        assertTrue(xstartup.contains("i3)"))
        assertTrue(xstartup.contains("chmod 700"))
        assertTrue(xstartup.contains("export GIO_USE_VFS=local"))
        assertTrue(xstartup.contains("export GTK_A11Y=none"))
        assertTrue(xstartup.contains("export GTK_USE_PORTAL=0"))
        assertTrue(xstartup.contains("gtk-enable-animations=0"))
        assertTrue(xstartup.contains("/Gtk/EnableAnimations"))
        assertTrue(xstartup.contains("/desktop-icons/show-thumbnails"))
        assertTrue(xstartup.contains(".loa_xfce_perf_v1"))
        assertTrue(xstartup.contains("/startup/ssh-agent/enabled"))
        assertTrue(xstartup.contains("/startup/gpg-agent/enabled"))
        assertTrue(xstartup.contains("Hidden=true"))

        assertFalse(DesktopConfigHelper.COMMON_VNCSERVER_WRAPPER.contains("pkill -f"))
        assertFalse(DesktopConfigHelper.buildVncServerScript().contains("pkill -f"))

        assertTrue(DesktopConfigHelper.buildVncServerScript().contains("VNC_LOG="))
        assertTrue(DesktopConfigHelper.buildVncServerScript().contains(">>\"${'$'}VNC_LOG\""))
        assertTrue(DesktopConfigHelper.COMMON_VNCSERVER_WRAPPER.contains("VNC_LOG="))
        assertTrue(DesktopConfigHelper.COMMON_VNCSERVER_WRAPPER.contains(">>\"\$VNC_LOG\""))

        val printfStart = DesktopConfigHelper.COMMON_VNCSERVER_WRAPPER.indexOf("printf '#!/bin/sh")
        val printfEnd = DesktopConfigHelper.COMMON_VNCSERVER_WRAPPER.indexOf("' > /usr/bin/vncserver")
        assertTrue(printfStart >= 0 && printfEnd > printfStart)
        val printfPayload = DesktopConfigHelper.COMMON_VNCSERVER_WRAPPER.substring(printfStart + "printf '".length, printfEnd)
        assertFalse("COMMON_VNCSERVER_WRAPPER printf payload must not contain unescaped single quotes", printfPayload.contains("'"))
    }

    @Test
    fun testBetaGuiAppsFlagAndBlenderWrapper() {
        val expectedBetaIds = setOf(
            "vscode_desktop",
            "blender_3d",
            "kdenlive_video",
            "gimp_editor",
            "libreoffice_suite",
            "geany_ide",
            "firefox_browser"
        )
        val actualBetaIds = com.devwithzachary.completelinuxinstaller.model.software.SoftwareRecipeCatalog.recipes
            .filter { it.isBeta }
            .map { it.id }
            .toSet()
        assertEquals(expectedBetaIds, actualBetaIds)

        val blenderCmd = com.devwithzachary.completelinuxinstaller.model.software.SoftwareRecipeCatalog.buildInstallCommand(
            "blender_3d",
            com.devwithzachary.completelinuxinstaller.model.PackageManagerType.DNF
        )
        assertNotNull(blenderCmd)
        assertTrue(blenderCmd!!.contains("--gpu-backend opengl"))
        assertTrue(blenderCmd.contains("LIBGL_ALWAYS_SOFTWARE=1"))
    }

    @Test
    fun testNativeX11DefaultsAndSessionCommand() {
        val state = DesktopUiState()
        assertEquals(DesktopBackend.NATIVE_X11, state.backend)
        assertEquals("Native X11", DesktopBackend.NATIVE_X11.label)
        assertEquals("VNC (Legacy)", DesktopBackend.VNC.label)

        val cmd = DesktopConfigHelper.buildNativeX11SessionCommand(
            displayNum = 0,
            userHome = "/home/alice",
            targetUser = "alice",
            audioEnabled = true,
            desktopEnv = DesktopEnvironment.LXQT,
            layoutPreset = DesktopLayoutPreset.PHONE_COMPACT
        )
        assertTrue(cmd.contains("export DISPLAY=:0;"))
        assertTrue(cmd.contains("export LOA_DESKTOP_ENV=lxqt;"))
        assertTrue(cmd.contains("export LOA_LAYOUT_PRESET=phone;"))
        assertTrue(cmd.contains("/tmp/runtime-alice"))
        assertTrue(cmd.contains("chmod 700"))
        assertTrue(cmd.contains("export XDG_RUNTIME_DIR="))
        assertTrue(cmd.contains("export PULSE_SERVER=tcp:127.0.0.1:${DesktopConfigHelper.DEFAULT_PULSE_AUDIO_PORT};"))
        assertTrue(cmd.contains("HOME=/home/alice"))
        assertTrue(cmd.contains("USER=alice"))
        assertTrue(cmd.contains("xstartup"))
        assertFalse("Native X11 session command must not contain single quotes (breaks su -c '...')", cmd.contains("'"))
        assertFalse("Native X11 session command must not delete /tmp/.X11-unix/X* owned by :x11", cmd.contains("/tmp/.X11-unix"))

        val cmdNoAudio = DesktopConfigHelper.buildNativeX11SessionCommand(
            displayNum = 0,
            userHome = "/home/alice",
            targetUser = "alice",
            audioEnabled = false
        )
        assertFalse(cmdNoAudio.contains("PULSE_SERVER"))
        assertFalse(cmdNoAudio.contains("'"))
    }

    @Test
    fun testResolveXkbConfigRoot_prefersXkeyboardConfig2AndHandlesMissing() {
        val tempRoot = java.nio.file.Files.createTempDirectory("xkb_test").toFile()
        try {
            assertNull(DesktopConfigHelper.resolveXkbConfigRoot(tempRoot))

            val x11Xkb = java.io.File(tempRoot, "usr/share/X11/xkb").apply { mkdirs() }
            java.io.File(x11Xkb, "rules").mkdirs()
            assertEquals(x11Xkb.absolutePath, DesktopConfigHelper.resolveXkbConfigRoot(tempRoot)?.absolutePath)

            val xkb2 = java.io.File(tempRoot, "usr/share/xkeyboard-config-2").apply { mkdirs() }
            java.io.File(xkb2, "rules").mkdirs()
            assertEquals(xkb2.absolutePath, DesktopConfigHelper.resolveXkbConfigRoot(tempRoot)?.absolutePath)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun testExternalMonitorPresetsAndToolbarShortcutSerialization() {
        assertEquals(144, DesktopLayoutPreset.EXTERNAL_HIDPI.xftDpi)
        assertEquals("hidpi", DesktopLayoutPreset.EXTERNAL_HIDPI.envValue)
        assertTrue(DesktopResolution.DEFAULT_PRESETS.contains(DesktopResolution.QHD_1440P))
        assertTrue(DesktopResolution.DEFAULT_PRESETS.contains(DesktopResolution.UHD_4K))

        val custom = listOf(
            DesktopToolbarShortcut.CTRL_ALT_T,
            DesktopToolbarShortcut.RIGHT_CLICK,
            DesktopToolbarShortcut.F11
        )
        val serialized = DesktopToolbarShortcut.serialize(custom)
        assertEquals("ctrl_alt_t,right_click,f11", serialized)
        assertEquals(custom, DesktopToolbarShortcut.deserialize(serialized))
        assertEquals(DesktopToolbarShortcut.DEFAULT_SHORTCUTS, DesktopToolbarShortcut.deserialize(null))
        assertTrue(DesktopToolbarShortcut.deserialize("").isEmpty())
    }
}
