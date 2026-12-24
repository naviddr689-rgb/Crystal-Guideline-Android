package com.crystal.guideline;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

public class OverlayService extends Service {
    private static volatile OverlayService instance;
    private WindowManager windowManager;
    private GuidelineOverlayView guideView;
    private TextView control;
    private WindowManager.LayoutParams guideParams;
    private WindowManager.LayoutParams controlParams;
    private boolean guideVisible = true;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        addGuide();
        addControl();
    }

    public static void updateDebugStatus(String status) {
        OverlayService s = instance;
        if (s != null && s.guideView != null) s.guideView.post(() -> s.guideView.setDebugStatus(status));
    }

    public static void updateDetectedBalls(java.util.List<BallDetector.Ball> balls) {
        OverlayService s = instance;
        if (s != null && s.guideView != null && balls != null) {
            final java.util.List<BallDetector.Ball> copy = new java.util.ArrayList<>(balls);
            s.guideView.post(() -> s.guideView.setDetectedBalls(copy));
        }
    }

    private int overlayType() {
        return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    }

    private void addGuide() {
        guideView = new GuidelineOverlayView(this);
        guideParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        guideParams.gravity = Gravity.TOP | Gravity.START;
        windowManager.addView(guideView, guideParams);
    }

    private void addControl() {
        control = new TextView(this);
        control.setText("CG  ●");
        control.setTextColor(Color.WHITE);
        control.setTextSize(14);
        control.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        control.setGravity(Gravity.CENTER);
        control.setPadding(18, 12, 18, 12);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(35, 35, 42));
        bg.setCornerRadius(48);
        bg.setStroke(2, Color.RED);
        control.setBackground(bg);

        controlParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        controlParams.gravity = Gravity.TOP | Gravity.START;
        controlParams.x = 24;
        controlParams.y = 180;

        control.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float downX, downY;
            private boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = controlParams.x;
                        startY = controlParams.y;
                        downX = event.getRawX();
                        downY = event.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - downX);
                        int dy = (int) (event.getRawY() - downY);
                        if (Math.abs(dx) + Math.abs(dy) > 8) moved = true;
                        controlParams.x = Math.max(0, startX + dx);
                        controlParams.y = Math.max(0, startY + dy);
                        windowManager.updateViewLayout(control, controlParams);
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) toggleGuide();
                        return true;
                    default:
                        return true;
                }
            }
        });
        windowManager.addView(control, controlParams);
    }

    private void toggleGuide() {
        guideVisible = !guideVisible;
        if (guideView != null) guideView.setVisibility(guideVisible ? View.VISIBLE : View.GONE);
        if (control != null) control.setText(guideVisible ? "CG  ●" : "CG  ○");
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        if (windowManager != null) {
            if (guideView != null) windowManager.removeView(guideView);
            if (control != null) windowManager.removeView(control);
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
