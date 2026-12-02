package com.devwithzachary.completelinuxinstaller.x11;

import android.os.ParcelFileDescriptor;
import android.view.Surface;

import androidx.annotation.Keep;

import dalvik.annotation.optimization.CriticalNative;

@Keep
public class X11ServerBridge {
    static {
        System.loadLibrary("Xlorie");
    }

    private volatile Runnable readyListener;

    public void setReadyListener(Runnable listener) {
        this.readyListener = listener;
    }

    // Native methods registered by registerCmdEntryPointNatives in cmdentrypoint.cpp
    public native boolean start(String[] args);
    public native ParcelFileDescriptor getXConnection();
    public native void windowChanged(Surface surface);
    public native void cursorWindowChanged(Surface surface);
    public native ParcelFileDescriptor getLogcatOutput();
    public native void reportFatalError(String message);

    @CriticalNative
    public static native boolean connected();

    // Callbacks invoked from native code
    @SuppressWarnings("unused")
    void sendBroadcast() {
        Runnable listener = readyListener;
        if (listener != null) {
            listener.run();
        }
    }

    @SuppressWarnings("unused")
    void sendBroadcastDelayed() {
        Runnable listener = readyListener;
        if (listener != null) {
            listener.run();
        }
    }

    @SuppressWarnings("unused")
    void setDocumentTag(String tag) {
        // Unused in embedded mode
    }
}
