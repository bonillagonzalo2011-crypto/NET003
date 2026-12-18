package com.net003.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private final String[] titles = {
            "Display over other apps", "VPN", "Notifications", "Battery optimization"};
    private final String[] subs = {
            "For the floating button", "To connect and cut",
            "To show the status", "Unrestricted"};
    private final Button[] rows = new Button[4];
    private Button go;
    private boolean askedNotif = false;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(dp(20), dp(48), dp(20), dp(24));

        TextView title = new TextView(this);
        title.setText("NET 003");
        title.setTextSize(26);
        title.setTextColor(0xFF111111);
        title.setPadding(0, 0, 0, dp(22));
        root.addView(title);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button r = new Button(this);
            r.setAllCaps(false);
            r.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            r.setTextSize(16);
            r.setPadding(dp(16), dp(12), dp(16), dp(12));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFFF6F7F9);
            bg.setCornerRadius(dp(14));
            bg.setStroke(dp(1), 0xFFE5E7EB);
            r.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            r.setLayoutParams(lp);
            r.setOnClickListener(v -> ask(idx));
            rows[i] = r;
            root.addView(r);
        }

        go = new Button(this);
        go.setAllCaps(false);
        go.setTextSize(17);
        go.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        glp.topMargin = dp(18);
        go.setLayoutParams(glp);
        go.setOnClickListener(v -> {
            Intent i = new Intent(this, FloatService.class);
            if (FloatService.running) {
                stopService(i);
            } else {
                startForegroundService(i);
            }
            go.postDelayed(this::refresh, 400);
        });
        root.addView(go);

        setContentView(root);
    }

    private boolean has(int i) {
        switch (i) {
            case 0:
                return Settings.canDrawOverlays(this);
            case 1:
                return VpnService.prepare(this) == null;
            case 2:
                return getSystemService(NotificationManager.class).areNotificationsEnabled();
            default:
                return getSystemService(PowerManager.class)
                        .isIgnoringBatteryOptimizations(getPackageName());
        }
    }

    private void ask(int i) {
        if (has(i)) return;
        String pkg = "package:" + getPackageName();
        switch (i) {
            case 0:
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse(pkg)));
                break;
            case 1: {
                Intent in = VpnService.prepare(this);
                if (in != null) startActivityForResult(in, 10);
                break;
            }
            case 2: {
                if (Build.VERSION.SDK_INT >= 33 && !askedNotif) {
                    askedNotif = true;
                    requestPermissions(
                            new String[]{Manifest.permission.POST_NOTIFICATIONS}, 20);
                } else {
                    Intent in = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                    in.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                    startActivity(in);
                }
                break;
            }
            default:
                startActivity(new Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse(pkg)));
                break;
        }
    }

    private void refresh() {
        boolean all = true;
        for (int i = 0; i < 4; i++) {
            boolean g = has(i);
            all = all && g;
            rows[i].setText(titles[i] + "\n" + (g ? "Granted" : subs[i] + " - tap to grant"));
            rows[i].setTextColor(g ? 0xFF16A34A : 0xFF111111);
        }
        boolean on = FloatService.running;
        go.setText(on ? "Deactivate" : "Activate");
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(on ? 0xFF111111 : 0xFFE11D2E);
        gb.setCornerRadius(dp(40));
        go.setBackground(gb);
        boolean enabled = on || all;
        go.setEnabled(enabled);
        go.setAlpha(enabled ? 1f : 0.35f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        refresh();
    }
}
