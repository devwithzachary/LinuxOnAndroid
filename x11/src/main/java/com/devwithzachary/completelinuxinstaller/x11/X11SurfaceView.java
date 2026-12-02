package com.devwithzachary.completelinuxinstaller.x11;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Rect;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import androidx.annotation.Keep;
import androidx.annotation.NonNull;

import dalvik.annotation.optimization.CriticalNative;
import dalvik.annotation.optimization.FastNative;

import java.nio.charset.StandardCharsets;

@Keep
@SuppressLint("ViewConstructor")
public class X11SurfaceView extends SurfaceView implements SurfaceHolder.Callback {

    private static final String TAG = "X11SurfaceView";

    static {
        System.loadLibrary("Xlorie");
    }

    public interface ConnectionListener {
        void onConnectionStateChanged(boolean connected);
    }

    @SuppressWarnings("unused") // Written by native code in activity.cpp
    long lastServerHeartbeat = 0L;

    private long nativePtr = 0L;
    private final ClipboardManager clipboardManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile IX11ServerInterface serverInterface;
    private volatile ConnectionListener connectionListener;

    private int surfaceWidth = 0;
    private int surfaceHeight = 0;
    private int configuredLogicalWidth = 0;
    private int configuredLogicalHeight = 0;
    private boolean automaticResolution = true;
    private int uiScalePercent = 100;
    private int lastSentLogicalWidth = 0;
    private int lastSentLogicalHeight = 0;
    private int lastSentSurfaceWidth = 0;
    private int lastSentSurfaceHeight = 0;
    private Surface attachedSurface = null;
    private boolean hasCenteredInitialCursor = false;

    private final Rect shownViewport = new Rect();
    private float sourceLeft = 0f;
    private float sourceTop = 0f;
    private float sourceWidth = 0f;
    private float sourceHeight = 0f;

    private boolean clipboardSyncActive = false;
    private boolean suppressNextClipEvent = false;
    private String lastClipText = "";

    private final ClipboardManager.OnPrimaryClipChangedListener clipChangedListener = () -> {
        if (!clipboardSyncActive || suppressNextClipEvent) {
            suppressNextClipEvent = false;
            return;
        }
        if (nativePtr != 0L && connected(nativePtr)) {
            sendClipboardAnnounce(nativePtr);
        }
    };

    public X11SurfaceView(Context context) {
        super(context);
        this.clipboardManager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        this.nativePtr = nativeInit();
        getHolder().addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void setConnectionListener(ConnectionListener listener) {
        this.connectionListener = listener;
    }

    public void attachServer(IX11ServerInterface server) {
        Surface currentSurface = getHolder().getSurface();
        if (this.serverInterface == server
                && nativePtr != 0L
                && connected(nativePtr)
                && currentSurface != null
                && attachedSurface == currentSurface) {
            return;
        }
        this.serverInterface = server;
        if (currentSurface != null && currentSurface.isValid() && surfaceWidth > 0 && surfaceHeight > 0) {
            syncSurfaceAndConnect();
        }
    }

    public void detachServer() {
        IX11ServerInterface server = this.serverInterface;
        this.serverInterface = null;
        this.attachedSurface = null;
        this.hasCenteredInitialCursor = false;
        if (server != null) {
            try {
                server.windowChanged(null);
            } catch (RemoteException ignored) {
            }
        }
    }

    public void configureResolution(int logicalWidth, int logicalHeight, boolean isAutomatic, int uiScalePercent) {
        int clampedScale = Math.max(75, Math.min(300, uiScalePercent));
        if (this.configuredLogicalWidth == logicalWidth
                && this.configuredLogicalHeight == logicalHeight
                && this.automaticResolution == isAutomatic
                && this.uiScalePercent == clampedScale) {
            return;
        }
        this.configuredLogicalWidth = logicalWidth;
        this.configuredLogicalHeight = logicalHeight;
        this.automaticResolution = isAutomatic;
        this.uiScalePercent = clampedScale;
        if (nativePtr != 0L && surfaceWidth > 0 && surfaceHeight > 0) {
            applyViewportAndWindowSize();
        }
    }

    public int getLogicalWidth() {
        if (!automaticResolution && configuredLogicalWidth > 0) {
            return configuredLogicalWidth;
        }
        if (surfaceWidth <= 0) return 1280;
        float scale = uiScalePercent / 100f;
        int raw = Math.round(surfaceWidth / scale);
        return Math.max(320, Math.min(3840, (raw / 2) * 2));
    }

    public int getLogicalHeight() {
        if (!automaticResolution && configuredLogicalHeight > 0) {
            return configuredLogicalHeight;
        }
        if (surfaceHeight <= 0) return 720;
        float scale = uiScalePercent / 100f;
        int raw = Math.round(surfaceHeight / scale);
        return Math.max(320, Math.min(3840, (raw / 2) * 2));
    }

    private void applyViewportAndWindowSize() {
        int lw = getLogicalWidth();
        int lh = getLogicalHeight();
        boolean logicalChanged = (lw != lastSentLogicalWidth || lh != lastSentLogicalHeight);
        boolean surfaceChanged = (surfaceWidth != lastSentSurfaceWidth || surfaceHeight != lastSentSurfaceHeight);
        if (logicalChanged) {
            sendWindowChange(nativePtr, lw, lh, 60, "LinuxOnAndroid");
        }
        if (logicalChanged || surfaceChanged) {
            setViewport(nativePtr, 0, 0, surfaceWidth, surfaceHeight, lw, lh, 0);
            lastSentLogicalWidth = lw;
            lastSentLogicalHeight = lh;
            lastSentSurfaceWidth = surfaceWidth;
            lastSentSurfaceHeight = surfaceHeight;
        }
    }

    private void syncSurfaceAndConnect() {
        IX11ServerInterface server = this.serverInterface;
        Surface surface = getHolder().getSurface();
        if (server == null || nativePtr == 0L || surface == null || !surface.isValid() || surfaceWidth <= 0 || surfaceHeight <= 0) {
            return;
        }

        try {
            if (attachedSurface != surface) {
                server.windowChanged(surface);
                attachedSurface = surface;
            }
            if (!connected(nativePtr)) {
                ParcelFileDescriptor pfd = server.getXConnection();
                if (pfd != null) {
                    connect(nativePtr, pfd.detachFd());
                    lastSentLogicalWidth = 0;
                    lastSentLogicalHeight = 0;
                    lastSentSurfaceWidth = 0;
                    lastSentSurfaceHeight = 0;
                }
                setFiltering(nativePtr, GLES20.GL_LINEAR);
            }
            applyViewportAndWindowSize();
            if (!hasCenteredInitialCursor) {
                sendPointerMove(getLogicalWidth() / 2f, getLogicalHeight() / 2f, false);
                hasCenteredInitialCursor = true;
            }
            enableClipboardSync(true);
            if (connectionListener != null) {
                connectionListener.onConnectionStateChanged(connected(nativePtr));
            }
        } catch (Throwable t) {
            Log.e(TAG, "Failed to sync X11 surface or connect", t);
        }
    }

    private void enableClipboardSync(boolean enabled) {
        if (nativePtr == 0L) return;
        setClipboardSyncEnabled(nativePtr, enabled, false);
        if (enabled && !clipboardSyncActive && clipboardManager != null) {
            clipboardManager.addPrimaryClipChangedListener(clipChangedListener);
            clipboardSyncActive = true;
        } else if (!enabled && clipboardSyncActive && clipboardManager != null) {
            clipboardManager.removePrimaryClipChangedListener(clipChangedListener);
            clipboardSyncActive = false;
        }
    }

    public void sendPointerMove(float x, float y, boolean relative) {
        if (nativePtr != 0L) {
            sendMouseEvent(nativePtr, x, y, 0, false, relative);
        }
    }

    public void sendPointerButton(float x, float y, int button, boolean down, boolean relative) {
        if (nativePtr != 0L) {
            sendMouseEvent(nativePtr, x, y, button, down, relative);
        }
    }

    public void sendScroll(float dx, float dy) {
        if (nativePtr != 0L) {
            sendMouseEvent(nativePtr, dx, dy, 4, false, true);
        }
    }

    public void sendDirectTouch(int action, int id, int x, int y) {
        if (nativePtr != 0L) {
            sendTouchEvent(nativePtr, action, id, x, y);
        }
    }

    public boolean sendHardwareKey(int scanCode, int keyCode, boolean down) {
        if (nativePtr == 0L) return false;
        return sendKeyEvent(nativePtr, scanCode, keyCode, down);
    }

    public void sendUtf8Text(String text) {
        if (nativePtr != 0L && text != null && !text.isEmpty()) {
            sendTextEvent(nativePtr, text.getBytes(StandardCharsets.UTF_8));
        }
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        Rect frame = holder.getSurfaceFrame();
        surfaceWidth = Math.max(1, frame.width());
        surfaceHeight = Math.max(1, frame.height());
        syncSurfaceAndConnect();
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
        surfaceWidth = Math.max(1, width);
        surfaceHeight = Math.max(1, height);
        syncSurfaceAndConnect();
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        attachedSurface = null;
        IX11ServerInterface server = this.serverInterface;
        if (server != null) {
            try {
                server.windowChanged(null);
            } catch (RemoteException ignored) {
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        enableClipboardSync(false);
        detachServer();
        long ptr = nativePtr;
        nativePtr = 0L;
        if (ptr != 0L) {
            nativeDestroy(ptr);
        }
        super.onDetachedFromWindow();
    }

    // ---- Callbacks invoked from native code (activity.cpp) ----

    @SuppressWarnings("unused")
    void onClientConnectedStateChanged() {
        boolean isConn = nativePtr != 0L && connected(nativePtr);
        if (connectionListener != null) {
            mainHandler.post(() -> {
                if (connectionListener != null) {
                    connectionListener.onConnectionStateChanged(isConn);
                }
            });
        }
    }

    @SuppressWarnings("unused")
    void setClipboardText(String text) {
        if (clipboardManager == null || text == null || text.equals(lastClipText)) return;
        lastClipText = text;
        mainHandler.post(() -> {
            suppressNextClipEvent = true;
            clipboardManager.setPrimaryClip(ClipData.newPlainText("X11", text));
        });
    }

    @SuppressWarnings("unused")
    void requestClipboard() {
        if (clipboardManager == null || nativePtr == 0L) return;
        mainHandler.post(() -> {
            ClipData clip = clipboardManager.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence cs = clip.getItemAt(0).coerceToText(getContext());
                if (cs != null) {
                    String str = cs.toString();
                    lastClipText = str;
                    sendClipboardEvent(nativePtr, str.getBytes(StandardCharsets.UTF_8));
                    return;
                }
            }
            sendClipboardEvent(nativePtr, new byte[0]);
        });
    }

    @SuppressWarnings("unused")
    void setRendererViewport(int x, int y, int width, int height,
                             float sourceLeft, float sourceTop, float sourceWidth, float sourceHeight) {
        shownViewport.set(x, y, x + width, y + height);
        this.sourceLeft = sourceLeft;
        this.sourceTop = sourceTop;
        this.sourceWidth = sourceWidth;
        this.sourceHeight = sourceHeight;
    }

    @SuppressWarnings("unused")
    void resetIme() {
        // Handled by host Compose keyboard controls
    }

    @SuppressWarnings("unused")
    void onSyncReply(int serial) {
        // Optional frame sync callback
    }

    // ---- Native methods registered by activity.cpp ----

    @FastNative private native long nativeInit();
    @FastNative private native void nativeDestroy(long ptr);
    @FastNative private native void setFiltering(long ptr, int filtering);
    @FastNative private native void setClipboardSyncEnabled(long ptr, boolean enabled, boolean ignored);
    @FastNative private native void sendClipboardAnnounce(long ptr);
    @FastNative private native void sendClipboardEvent(long ptr, byte[] text);
    @FastNative private native void sendWindowChange(long ptr, int width, int height, int framerate, String name);
    @FastNative private native void setViewport(long ptr, int x, int y, int width, int height, int expectedWidth, int expectedHeight, int hiddenBottom);
    @FastNative private native void setRendererZoom(long ptr, int percent);
    @FastNative private native void setZoomAnchor(long ptr, float sourceX, float sourceY, float fracX, float fracY);
    @FastNative private native void clearZoomAnchor(long ptr);
    @FastNative private native void setFollowCursorPan(long ptr, boolean enabled);
    @FastNative private native long getCursorPosition(long ptr);
    @FastNative private native boolean getCursorState(long ptr, int[] state);
    @FastNative private native void sendSync(long ptr, int serial);

    @FastNative private static native void connect(long ptr, int fd);
    @CriticalNative private static native boolean connected(long ptr);
    @FastNative private static native void startLogcat(long ptr, int fd);
    @FastNative private native void sendMouseEvent(long ptr, float x, float y, int whichButton, boolean buttonDown, boolean relative);
    @FastNative private native void sendTouchEvent(long ptr, int action, int id, int x, int y);
    @FastNative private native void sendStylusEvent(long ptr, float x, float y, int pressure, int tiltX, int tiltY, int orientation, int buttons, boolean eraser, boolean mouseMode);
    @FastNative private native void requestStylusEnabled(long ptr, boolean enabled);
    @FastNative private native void sendLockKeysState(long ptr, int state);
    @FastNative private native boolean sendKeyEvent(long ptr, int scanCode, int keyCode, boolean keyDown);
    @FastNative private native void sendTextEvent(long ptr, byte[] text);
    @CriticalNative private static native boolean requestConnection(long ptr);
    @CriticalNative public static native long getLastInputTimestamp();
    @CriticalNative public static native void markUserActivity();

    @Keep
    static class CriticalNativeProbe {
        @CriticalNative
        static native boolean probe(long value);
    }
}
