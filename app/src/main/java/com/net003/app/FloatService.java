package com.net003.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Canvas;
import android.graphics.Paint;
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

    // Tiempo de espera antes de cortar la VPN (en milisegundos).
    // 3000 = 3 segundos. Cambia este numero si quieres mas o menos tiempo.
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
                "net003", "NET 003", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "net003")
                .setContentTitle("NET 003")
                .setContentText("Floating button is on")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void addButton() {
        int s = dp(68);
        final int slop = dp(12);
        btn = new SnowButton(this);
        lp = new WindowManager.LayoutParams(
                s, s,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = getResources().getDisplayMetrics().widthPixels - s - dp(20);
        lp.y = dp(300);
        btn.setCut(CutVpnService.active);

        btn.setOnTouchListener(new View.OnTouchListener() {
            int sx, sy;
            float tx, ty;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = lp.x;
                        sy = lp.y;
                        tx = e.getRawX();
                        ty = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - tx;
                        float dy = e.getRawY() - ty;
                        if (!moved && Math.hypot(dx, dy) > slop) moved = true;
                        if (moved) {
                            lp.x = sx + (int) dx;
                            lp.y = sy + (int) dy;
                            wm.updateViewLayout(v, lp);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (!moved) toggle();
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        return true;
                    default:
                        return false;
                }
            }
        });

        wm.addView(btn, lp);
    }

    private void toggle() {
        if (CutVpnService.active) {
            CutVpnService.restoreNow();
            if (btn != null) btn.setCut(false);
        } else if (pending) {
            handler.removeCallbacks(cutTask);
            pending = false;
        } else {
            pending = true;
            handler.postDelayed(cutTask, CUT_DELAY_MS);
        }
    }

    static void refresh() {
        final FloatService s = inst;
        if (s != null && s.btn != null) {
            s.btn.post(() -> {
                if (s.btn != null) s.btn.setCut(CutVpnService.active);
            });
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(cutTask);
        pending = false;
        try {
            if (btn != null) wm.removeView(btn);
        } catch (Exception ignored) {
        }
        btn = null;
