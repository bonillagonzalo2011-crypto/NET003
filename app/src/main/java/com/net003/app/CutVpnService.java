package com.net003.app;

import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;

public class CutVpnService extends VpnService {

    static volatile boolean active = false;
    private static CutVpnService inst;
    private ParcelFileDescriptor pfd;

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
    }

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

    private void closeTunnel() {
        try {
            if (pfd != null) pfd.close();
        } catch (Exception ignored) {
        }
        pfd = null;
        active = false;
        FloatService.refresh();
    }

    static void restoreNow() {
        CutVpnService s = inst;
        if (s != null) s.closeTunnel();
        active = false;
        FloatService.refresh();
    }

    @Override
    public void onRevoke() {
        closeTunnel();
        stopSelf();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        closeTunnel();
        inst = null;
        super.onDestroy();
    }
}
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
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

public class FloatService extends Service {

    static volatile boolean running = false;
    static FloatService inst;

    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private SnowButton btn;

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
        } else {
            startService(new Intent(this, CutVpnService.class));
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
        try {
            if (btn != null) wm.removeView(btn);
        } catch (Exception ignored) {
        }
        btn = null;
        CutVpnService.restoreNow();
        stopService(new Intent(this, CutVpnService.class));
        inst = null;
        running = false;
        super.onDestroy();
    }

    static class SnowButton extends View {
        private boolean cut = false;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint snow = new Paint(Paint.ANTI_ALIAS_FLAG);

        SnowButton(Context c) {
            super(c);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0x40FFFFFF);
            ring.setStyle(Paint.Style.STROKE);
            snow.setStyle(Paint.Style.STROKE);
            snow.setStrokeCap(Paint.Cap.ROUND);
        }

        void setCut(boolean c) {
            cut = c;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth();
            float c = w / 2f;
            int col = cut ? 0xFFE11D2E : 0xFFFFFFFF;

            ring.setStrokeWidth(4 * d);
            ring.setColor(col);
            canvas.drawCircle(c, c, c - 2 * d, fill);
            canvas.drawCircle(c, c, c - 2 * d, ring);

            snow.setStrokeWidth(2 * d);
            snow.setColor(col);
            float r = w * 0.27f;
            for (int i = 0; i < 6; i++) {
                canvas.save();
                canvas.rotate(i * 60, c, c);
                canvas.drawLine(c, c, c, c - r, snow);
                canvas.drawLine(c, c - r * 0.55f, c - r * 0.28f, c - r * 0.85f, snow);
                canvas.drawLine(c, c - r * 0.55f, c + r * 0.28f, c - r * 0.85f, snow);
                canvas.restore();
            }
        }
    }
}
