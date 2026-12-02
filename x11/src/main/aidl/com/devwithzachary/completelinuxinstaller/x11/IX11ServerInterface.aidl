package com.devwithzachary.completelinuxinstaller.x11;

import android.os.ParcelFileDescriptor;
import android.view.Surface;

interface IX11ServerInterface {
    ParcelFileDescriptor getXConnection();
    void windowChanged(in Surface surface);
    void cursorWindowChanged(in Surface surface);
    boolean isConnected();
    boolean isServerReady();
    String getStartupError();
    void stopServer();
}
