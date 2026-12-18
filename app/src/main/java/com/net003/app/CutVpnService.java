package com.net003.app;

import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;

public class CutVpnService extends VpnService {

    static volatile boolean active = false;
    private ParcelFileDescriptor pfd;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (pfd == null) {
            try {
                pfd = new Builder()
                        .setSession("NET 003")
                        .addAddress("10.8.0.2", 32)
                        .addRoute("0.0.0.0", 0)
                        .addAddress("fd00:8::2", 128)
                        .addRoute("::", 0)
                        .establish();
            } catch (Exception e) {
                pfd = null;
            }
        }
        active = pfd != null;
        FloatService.refresh();
        if (!active) stopSelf();
        return START_NOT_STICKY;
    }

    @Override
    public void onRevoke() {
        stopSelf();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        try {
            if (pfd != null) pfd.close();
        } catch (Exception ignored) {
        }
        pfd = null;
        active = false;
        FloatService.refresh();
        super.onDestroy();
    }
}
