package com.devwithzachary.completelinuxinstaller.x11

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.system.Os
import android.util.Log
import android.view.Surface
import java.io.File

/**
 * Hosts the embedded X.Org (`libXlorie.so`) server in an isolated `:x11` process
 * so any X server exit or FatalError cannot terminate the main app process.
 */
class X11ServerService : Service() {

    companion object {
        private const val TAG = "X11ServerService"
        const val EXTRA_TMP_DIR = "extra_tmp_dir"
        const val EXTRA_DISPLAY_NUMBER = "extra_display_number"
        const val EXTRA_XKB_CONFIG_ROOT = "extra_xkb_config_root"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bridge = X11ServerBridge()

    @Volatile
    private var started = false

    @Volatile
    private var socketPath: String? = null

    @Volatile
    private var lastStartupError: String? = null

    @Volatile
    private var readyCallbackFired = false

    private val binder = object : IX11ServerInterface.Stub() {
        override fun getXConnection(): ParcelFileDescriptor? {
            return bridge.getXConnection()
        }

        override fun windowChanged(surface: Surface?) {
            bridge.windowChanged(surface)
        }

        override fun cursorWindowChanged(surface: Surface?) {
            bridge.cursorWindowChanged(surface)
        }

        override fun isConnected(): Boolean {
            return X11ServerBridge.connected()
        }

        override fun isServerReady(): Boolean {
            if (this@X11ServerService.readyCallbackFired) return true
            val path = this@X11ServerService.socketPath ?: return false
            return File(path).exists()
        }

        override fun getStartupError(): String? = this@X11ServerService.lastStartupError

        override fun stopServer() {
            stopSelf()
            mainHandler.postDelayed({
                Process.killProcess(Process.myPid())
            }, 50L)
        }
    }

    override fun onBind(intent: Intent?): IBinder {
        ensureServerStarted(intent)
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        return false
    }

    @Synchronized
    private fun ensureServerStarted(intent: Intent?) {
        if (started) return

        val tmpDirPath = intent?.getStringExtra(EXTRA_TMP_DIR)
        val displayNum = intent?.getIntExtra(EXTRA_DISPLAY_NUMBER, 0) ?: 0
        val xkbConfigRoot = intent?.getStringExtra(EXTRA_XKB_CONFIG_ROOT)
        if (tmpDirPath.isNullOrBlank()) {
            lastStartupError = "EXTRA_TMP_DIR is missing; cannot start X11 server"
            Log.e(TAG, lastStartupError!!)
            return
        }
        if (xkbConfigRoot.isNullOrBlank() || !File(xkbConfigRoot).isDirectory) {
            lastStartupError = "XKB_CONFIG_ROOT is missing or not a directory: $xkbConfigRoot"
            Log.e(TAG, lastStartupError!!)
            return
        }

        try {
            val tmpDir = File(tmpDirPath)
            val x11UnixDir = File(tmpDir, ".X11-unix")
            if (!tmpDir.exists()) tmpDir.mkdirs()
            if (!x11UnixDir.exists()) x11UnixDir.mkdirs()

            // Remove stale lock/socket for this display before starting Xlorie
            File(tmpDir, ".X${displayNum}-lock").delete()
            File(x11UnixDir, "X$displayNum").delete()

            Os.setenv("TMPDIR", tmpDir.absolutePath, true)
            Os.setenv("XKB_CONFIG_ROOT", xkbConfigRoot, true)
            socketPath = File(x11UnixDir, "X$displayNum").absolutePath

            bridge.setReadyListener { readyCallbackFired = true }
            val ok = bridge.start(arrayOf(":$displayNum", "-ac"))
            started = ok
            if (!ok) {
                lastStartupError = "Embedded X11 server failed to start (TMPDIR=${tmpDir.absolutePath}, XKB_CONFIG_ROOT=$xkbConfigRoot)"
            }
            Log.i(TAG, "Xlorie start(:$displayNum) returned $ok with TMPDIR=${tmpDir.absolutePath} XKB_CONFIG_ROOT=$xkbConfigRoot")
        } catch (t: Throwable) {
            lastStartupError = "Failed to start Xlorie server: ${t.message ?: t.javaClass.simpleName}"
            Log.e(TAG, "Failed to start Xlorie server", t)
        }
    }
}
