package com.crystal.guideline;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;

public class OverlayService extends Service {

    private WindowManager windowManager;
    private LinearLayout panel;

    @Override
    public void onCreate() {
        super.onCreate();

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(16, 12, 16, 12);
        panel.setBackgroundColor(Color.argb(220, 25, 25, 35));

        Button close = new Button(this);
        close.setText("بستن راهنما");
        close.setOnClickListener(v -> stopSelf());

        Button guide = new Button(this);
        guide.setText("راهنمای مسیر (نسخه آزمایشی)");
        guide.setOnClickListener(v -> {
            guide.setText("راهنمای دستی فعال است");
        });

        panel.addView(guide);
        panel.addView(close);

        int overlayType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params =
                new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        overlayType,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                        PixelFormat.TRANSLUCENT
                );

        params.gravity = Gravity.TOP | Gravity.END;
        params.x = 20;
        params.y = 120;

        windowManager.addView(panel, params);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        if (panel != null && windowManager != null) {
            windowManager.removeView(panel);
            panel = null;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
