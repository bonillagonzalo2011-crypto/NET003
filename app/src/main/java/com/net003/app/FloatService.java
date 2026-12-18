package com.net003.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

public class FloatService extends Service {

    // Espera antes de cortar la VPN (milisegundos). 3000 = 3 segundos.
    private static final long CUT_DELAY_MS = 3000;

    static volatile boolean running = false;
    static FloatService inst;

    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private SnowButton btn;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pending = false;
    private final Runnable cutTask = new Runnable() {
        @Override
        public void run() {
            pending = false;
            startService(new Intent(FloatService.this, CutVpnService.class));
        }
    };

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        running = true;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent in, int flags, int id) {
        startAsForeground();
        if (btn == null) addButton();
        return START_STICKY;
    }

    private void startAsForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "net003", "NET 003", Notifi
